# SignEasy Africa — Samsung physical-device acceptance test

**Status:** Test procedure prepared. These steps must be performed on the actual Samsung phone; remote CI cannot substitute for device testing.

## Before testing

- Install only a test APK from the current CI artifact.
- Use synthetic PDFs and a test identity only. Do not upload a real ID, selfie or customer document during testing.
- Record device model, Android version, app version, APK SHA-256 and test date.
- Confirm enough free storage and use a PDF file that is safe to disclose.

## Test cases

| ID | Action | Expected result | Result |
|---|---|---|---|
| S01 | Launch app | Opens without crash | Pending |
| S02 | Import a PDF from Downloads | Correct document and page count appear | Pending |
| S03 | Import a non-PDF renamed .pdf | Rejected with clear message | Pending |
| S04 | Import a PDF larger than 30 MB | Rejected before parsing | Pending |
| S05 | Download a valid HTTPS PDF | Download completes and opens | Pending |
| S06 | Enter HTTP URL | Download remains disabled/rejected | Pending |
| S07 | Download link redirects to HTTP | Rejected | Pending |
| S08 | Draw, clear and redraw signature | Signature preview behaves correctly | Pending |
| S09 | Place signature on page 1 and page 2 | Both placements appear on correct pages | Pending |
| S10 | Save signed PDF to Downloads | File saved and reopens | Pending |
| S11 | Share signed PDF to another PDF viewer | Recipient app can open file | Pending |
| S12 | Compare same PDF fingerprint | Match | Pending |
| S13 | Modify PDF and compare fingerprint | No match | Pending |
| S14 | Open output in two independent PDF readers | Appearance and pages consistent | Pending |
| S15 | Rotate phone / background and resume | No data loss or crash | Pending |

## Report back

Send the test table with pass/fail and any exact error messages. Do not send passwords, keystore files, real identity documents or private signing keys.
