package africa.signeasy.institutional

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class InstitutionalCoreTest {
    @Test fun organisationBoundaryAndRolePermissionsAreEnforced() {
        val member = OrganisationMembership("org-a", "user-1", StaffRole.AUTHOR)
        assertTrue(AccessControl.allows(member, "org-a", Permission.CREATE_DOCUMENT))
        assertFalse(AccessControl.allows(member, "org-a", Permission.APPROVE_DOCUMENT))
        assertFalse(AccessControl.allows(member, "org-b", Permission.CREATE_DOCUMENT))
        assertFalse(AccessControl.allows(member.copy(active = false), "org-a", Permission.CREATE_DOCUMENT))
    }
    @Test fun approvalRequiresAssignedApproversAndAllSteps() {
        var request = ApprovalRequest("a1", "org-a", "doc-1", "author", listOf(ApprovalStep("manager"), ApprovalStep("director")))
        request = request.decide("manager", true)
        assertEquals(ApprovalStatus.PENDING, request.status)
        request = request.decide("director", true)
        assertEquals(ApprovalStatus.APPROVED, request.status)
        assertFalse(request.steps.any { it.decision == StepDecision.PENDING })
    }
    @Test fun rejectionIsTerminalAndSubmitterCannotBeApprover() {
        val request = ApprovalRequest("a1", "org-a", "doc-1", "author", listOf(ApprovalStep("manager")))
        assertEquals(ApprovalStatus.REJECTED, request.decide("manager", false).status)
        try { ApprovalRequest("a2", "org-a", "doc-2", "author", listOf(ApprovalStep("author"))); fail("Expected separation of duties") }
        catch (_: IllegalArgumentException) { }
    }
    @Test fun auditChainVerifies() {
        var now = Instant.parse("2026-12-18T10:00:00Z")
        val chain = AuditChain { now }
        chain.append("org-a", "user-1", "DOCUMENT_CREATED", "doc-1")
        now = now.plusSeconds(1)
        chain.append("org-a", "user-2", "DOCUMENT_APPROVED", "doc-1")
        assertTrue(chain.verify())
        assertEquals(2, chain.snapshot().size)
        assertNotEquals(chain.snapshot()[0].hash, chain.snapshot()[1].hash)
    }
}
