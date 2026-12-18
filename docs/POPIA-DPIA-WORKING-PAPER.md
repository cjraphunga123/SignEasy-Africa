# SignEasy Africa — POPIA working assessment (not a compliance certificate)

**Status:** Draft for the Information Officer, privacy counsel and security assessor. This is not legal advice and does not establish POPIA compliance.

## 1. Proposed processing and purpose

| Processing activity | Proposed purpose | Current status |
|---|---|---|
| Account identifiers and authentication events | Create and secure user accounts | Not yet implemented in this Android project |
| Document upload and signing | Carry out a user-requested signing workflow | Local-device PDF workflow exists |
| Identity verification | Reduce impersonation and bind a signer to an identity | Not active; no provider connected |
| Certificate issuance / remote signing | Create a certificate-backed signature after identity proofing and consent | Not active |
| Audit events | Establish evidence of user action and document lifecycle | Not implemented as a secure backend audit service |

Do not collect ID documents, selfies, face templates, biometric identifiers or identity numbers in production until the responsible party, lawful basis, purpose, minimum data set, retention period, operator contracts and safeguards have been approved.

## 2. Roles and accountability to determine

- Identify the legal entity that will act as the responsible party for each processing purpose.
- Identify whether SignEasy Africa is a service provider/operator for institutional customers or a responsible party for its own account and fraud-prevention purposes.
- Appoint and register the Information Officer and deputy Information Officers where applicable.
- Maintain a record of processing activities and the purposes, data categories, recipients, operators, storage locations and retention rules.
- Execute written operator agreements requiring confidentiality, security safeguards, incident support, subprocessor disclosure, deletion/return and audit cooperation.

## 3. Data minimisation and retention

Preferred design:
- Keep raw ID images/selfies with the verification provider where possible; do not copy them into SignEasy storage by default.
- Persist only a provider reference, verification outcome, assurance level, timestamps, consent/notice version and the minimum audit evidence needed.
- Do not store biometric templates or full ID numbers unless a documented legal and operational necessity is approved.
- Define retention by record category and purpose; automatically delete expired records and support verified access, correction and deletion requests, subject to lawful retention obligations.
- Never place identity data, access tokens, API secrets or signing keys in application logs, analytics, crash reports or GitHub.

## 4. Notices and data-subject processes

Before collection, prepare plain-language notices covering:
- responsible party contact details and Information Officer;
- purpose and lawful basis for each processing activity;
- required and optional data, and consequences of not providing optional information;
- identity provider, hosting providers, other recipients and relevant cross-border transfers;
- retention periods or criteria;
- rights to access, correction, objection and complaint, and how to exercise them;
- automated decision-making, manual review and appeal routes where applicable.

Record the notice version and affirmative actions. A generic checkbox is not a substitute for a complete lawful-basis assessment.

## 5. Security and incident response

- Complete and maintain a documented privacy impact assessment and security risk assessment before live KYC.
- Apply least privilege, MFA for administrators, encryption in transit and at rest, managed secrets, key rotation, audit logging and tested backups.
- Establish an incident response plan, breach triage, operator notification terms and a process for notifying the Regulator and affected data subjects when required.
- Test access controls, deletion, export, recovery, audit integrity and subprocessor controls.
- Assess hosting and identity-provider locations and any transfers outside South Africa against POPIA section 72 before enabling them.

## 6. Go-live evidence required

- [ ] Responsible-party/operator role map approved.
- [ ] Information Officer details and registration confirmed.
- [ ] Lawful-basis and purpose assessment signed off.
- [ ] Privacy notice and consent/notice records approved.
- [ ] Data-flow map, processing register and retention schedule approved.
- [ ] Operator agreements and subprocessor list reviewed.
- [ ] Cross-border transfer assessment completed.
- [ ] Privacy impact assessment and security risk assessment signed.
- [ ] Data-subject request process tested.
- [ ] Incident/breach response plan and contact tree tested.
- [ ] Special personal information and any prior-authorisation requirements assessed with counsel and the Information Regulator.
- [ ] Independent security test findings remediated or formally risk-accepted.

## 7. Legal reference points

Review the current POPIA text and Information Regulator guidance, especially lawful processing, special personal information, operator contracts, security safeguards, breach notifications and cross-border transfers. Final applicability must be determined by South African privacy counsel for the actual service, contracts, data flows and deployment locations.
