# SignEasy Africa — Public Preview Release 1.1.0

**Release status:** Public preview / pilot candidate  
**Android package:** `africa.signeasy`  
**Version:** 1.1.0 (version code 2)  
**Minimum Android version:** Android 8.0 (API 26)  
**Target SDK:** Android 15 (API 35)

## What this build does

- Select a PDF already stored on the Android device.
- Download a PDF from a direct HTTP or HTTPS PDF link (maximum 30 MB).
- Draw a handwritten signature using touch.
- Preview the PDF and move between pages.
- Place the signature at multiple positions and adjust its size.
- Add optional signer name and date text.
- Create a new signed PDF, save it to the device, or share it with another app.

## Important limitations

This release adds a visible handwritten signature image to the PDF. It does **not** currently provide identity verification, cryptographic/certificate-based PDF signatures, qualified trust services, multi-user approval workflows, central organisation accounts, tamper-evident audit trails, or server-side document retention. A visible signature image alone does not prove who signed or that a document has not subsequently been changed.

The app has not been independently security-audited or validated for legal, regulatory, procurement, accessibility, or institutional compliance. Institutions should conduct their own legal, privacy, security and records-management review before operational deployment.

## Download

The signed Android APK is currently available as a GitHub Actions artifact from the [successful release build](https://github.com/cjraphunga123/SignEasy-Africa/actions/runs/50186668556). The artifact is temporary and requires GitHub access; it is not yet a permanent public GitHub Release asset or an app-store listing.

## Before installing

Install only on a device you control. Review the requested permissions and test with non-confidential sample PDFs first. Keep original documents. Do not use this preview for sensitive or legally critical records until your organisation has completed its assessment.

## Pilot feedback

Please report device model, Android version, steps to reproduce, and screenshots with personal information removed in the repository's Issues section.

Project: https://github.com/cjraphunga123/SignEasy-Africa
