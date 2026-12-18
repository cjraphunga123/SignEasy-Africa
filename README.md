# SignEasy Africa

SignEasy Africa includes two separate deliverables:

- **Android app:** Kotlin + Jetpack Compose MVP for drawing a signature and sharing a PDF signature record.
- **Website:** a responsive, browser-based PDF signing tool in `/website`.

## Website features
- Upload and preview an existing PDF.
- Draw a signature using a finger, stylus, or mouse.
- Choose the PDF page and adjust signature position and width.
- Export a new PDF with the visible signature embedded.
- Save signed PDFs to device storage or share them with other apps.
- Android document verification can calculate and compare SHA-256 fingerprints against a separately trusted reference.
- The selected document is processed in the browser; this static website does not upload documents to an application server.

The website loads PDF-lib from jsDelivr to write the signed PDF. An internet connection is required for that library.

## Publish the website with GitHub Pages
1. Open the repository's **Settings → Pages**.
2. Set the build and deployment source to **GitHub Actions**.
3. Push changes to the `main` branch (or run **Deploy SignEasy Africa website** manually under Actions).
4. After the workflow succeeds, the site will be available at:
   `https://cjraphunga123.github.io/SignEasy-Africa/`

## Website scope and security
This website adds a visible handwritten signature image to a PDF. It does not provide identity verification, audit trails, cryptographic PDF signatures, or qualified electronic signatures. It is a client-side prototype, not a substitute for legal review or a secure signing platform. Users should only sign documents they are authorised to sign.

## Android build
Requirements: JDK 17, Android SDK 35, and Gradle 8.9-compatible tooling. Build with `gradle assembleDebug`; the APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.


## Verification scope

The Android app can compare a PDF's SHA-256 fingerprint with a trusted reference to detect byte-level changes. This is an integrity check only; it does not establish signer identity or validate a certificate-backed PDF signature. Identity verification is not active and requires an approved KYC provider, secure backend integration, and a POPIA/security review. See [the verification implementation notes](docs/VERIFICATION-IMPLEMENTATION.md) and [security/release gates](docs/SECURITY-AND-RELEASE-GATES.md).
