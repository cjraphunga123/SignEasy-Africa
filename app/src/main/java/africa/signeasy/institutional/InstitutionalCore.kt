package africa.signeasy.institutional

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant

enum class Permission { MANAGE_ORGANISATION, MANAGE_MEMBERS, VIEW_DOCUMENTS, CREATE_DOCUMENT, SIGN_DOCUMENT, APPROVE_DOCUMENT, VIEW_AUDIT_LOG, EXPORT_AUDIT_LOG }
enum class StaffRole(val permissions: Set<Permission>) {
    OWNER(Permission.entries.toSet()),
    ADMIN(setOf(Permission.MANAGE_MEMBERS, Permission.VIEW_DOCUMENTS, Permission.CREATE_DOCUMENT, Permission.SIGN_DOCUMENT, Permission.APPROVE_DOCUMENT, Permission.VIEW_AUDIT_LOG, Permission.EXPORT_AUDIT_LOG)),
    AUTHOR(setOf(Permission.VIEW_DOCUMENTS, Permission.CREATE_DOCUMENT)),
    SIGNER(setOf(Permission.VIEW_DOCUMENTS, Permission.SIGN_DOCUMENT)),
    APPROVER(setOf(Permission.VIEW_DOCUMENTS, Permission.APPROVE_DOCUMENT)),
    AUDITOR(setOf(Permission.VIEW_DOCUMENTS, Permission.VIEW_AUDIT_LOG, Permission.EXPORT_AUDIT_LOG)),
    VIEWER(setOf(Permission.VIEW_DOCUMENTS))
}
data class OrganisationMembership(val organisationId: String, val userId: String, val role: StaffRole, val active: Boolean = true)
object AccessControl {
    fun allows(membership: OrganisationMembership?, organisationId: String, permission: Permission): Boolean =
        membership != null && membership.active && membership.organisationId == organisationId && permission in membership.role.permissions
    fun require(membership: OrganisationMembership?, organisationId: String, permission: Permission) {
        check(allows(membership, organisationId, permission)) { "Access denied: active organisation membership with $permission is required." }
    }
}
enum class ApprovalStatus { DRAFT, PENDING, APPROVED, REJECTED }
data class ApprovalStep(val approverUserId: String, val decision: StepDecision = StepDecision.PENDING)
enum class StepDecision { PENDING, APPROVED, REJECTED }
data class ApprovalRequest(val id: String, val organisationId: String, val documentId: String, val submittedBy: String,
    val steps: List<ApprovalStep>, val status: ApprovalStatus = ApprovalStatus.PENDING, val createdAt: Instant = Instant.now()) {
    init {
        require(id.isNotBlank() && organisationId.isNotBlank() && documentId.isNotBlank() && submittedBy.isNotBlank())
        require(steps.isNotEmpty()) { "At least one approver is required." }
        require(steps.map { it.approverUserId }.distinct().size == steps.size) { "Approvers must be unique." }
        require(steps.none { it.approverUserId == submittedBy }) { "The submitter cannot approve their own request." }
    }
    fun decide(actorUserId: String, approve: Boolean): ApprovalRequest {
        check(status == ApprovalStatus.PENDING) { "This approval request is no longer pending." }
        val index = steps.indexOfFirst { it.approverUserId == actorUserId && it.decision == StepDecision.PENDING }
        check(index >= 0) { "Actor is not a pending approver for this request." }
        val updated = steps.toMutableList()
        updated[index] = updated[index].copy(decision = if (approve) StepDecision.APPROVED else StepDecision.REJECTED)
        val nextStatus = when { !approve -> ApprovalStatus.REJECTED; updated.all { it.decision == StepDecision.APPROVED } -> ApprovalStatus.APPROVED; else -> ApprovalStatus.PENDING }
        return copy(steps = updated, status = nextStatus)
    }
}
data class AuditRecord(val sequence: Long, val organisationId: String, val actorUserId: String, val action: String,
    val resourceId: String, val occurredAt: Instant, val previousHash: String, val hash: String)

/** Hash-chain primitive only. Production storage must be server-side, append-only and externally anchored. */
class AuditChain(private val clock: () -> Instant = { Instant.now() }) {
    private val records = mutableListOf<AuditRecord>()
    private var lastHash = GENESIS
    @Synchronized fun append(organisationId: String, actorUserId: String, action: String, resourceId: String): AuditRecord {
        require(listOf(organisationId, actorUserId, action, resourceId).all { it.isNotBlank() })
        val sequence = records.size.toLong() + 1
        val occurredAt = clock()
        val hash = digest(canonical(sequence, organisationId, actorUserId, action, resourceId, occurredAt, lastHash))
        return AuditRecord(sequence, organisationId, actorUserId, action, resourceId, occurredAt, lastHash, hash).also { records += it; lastHash = hash }
    }
    @Synchronized fun snapshot(): List<AuditRecord> = records.toList()
    @Synchronized fun verify(): Boolean {
        var previous = GENESIS
        records.forEachIndexed { index, record ->
            if (record.sequence != index + 1L || record.previousHash != previous) return false
            val expected = digest(canonical(record.sequence, record.organisationId, record.actorUserId, record.action, record.resourceId, record.occurredAt, previous))
            if (record.hash != expected) return false
            previous = record.hash
        }
        return true
    }
    private fun canonical(seq: Long, org: String, actor: String, action: String, resource: String, time: Instant, previous: String) =
        listOf(seq.toString(), org, actor, action, resource, time.toString(), previous).joinToString("\n")
    private fun digest(value: String): String = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(StandardCharsets.UTF_8)).joinToString("") { "%02x".format(it) }
    companion object { private const val GENESIS = "0".repeat(64) }
}
