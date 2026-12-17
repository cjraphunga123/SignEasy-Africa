# SignEasy Africa

Android MVP for capturing a handwritten signature on-screen and exporting a shareable PDF signature record.

## Current MVP
- Kotlin + Jetpack Compose interface
- Touch-based signature pad
- Clear and redraw
- Generate a PDF containing the captured signature and creation timestamp
- Share the PDF through Android's share sheet

## Build
Requirements: JDK 17, Android SDK 35, and Gradle 8.9-compatible tooling.

Open this repository in Android Studio and build the app with `gradle assembleDebug`.
The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Important scope
This MVP creates a PDF signature record. It does not yet import and sign an existing PDF, provide identity verification, apply a cryptographic PDF signature, or establish a qualified electronic signature. Users should review documents and only sign when authorised.
