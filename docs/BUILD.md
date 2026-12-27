# Android build

## Requirements

JDK 17, Python 3.11, Android SDK Platform 35, Build Tools 35.0.0, and internet access are required. Gradle Wrapper 8.10.2 is included in the project. Set the SDK location with `ANDROID_HOME` or open the project root in Android Studio. Do not commit keys or the `local.properties` file.

Run from the repository root on Linux and macOS:

```sh
chmod +x gradlew
./gradlew :app:assembleDebug
```

On Windows, run in PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
```

The debug package is generated at `app/build/outputs/apk/debug/app-debug.apk`. The first run requires access to Google Maven, Maven Central, Gradle, and Python packages.

## Distribution

1. In Android Studio, follow **Build → Generate Signed App Bundle or APK → APK**.
2. Create your own signing key or select an existing one. Back up the key and password in a safe place.
3. Select the release variant. `./gradlew :app:assembleRelease` from the command line produces an unsigned APK without custom signing configuration.
4. Verify the signature with `apksigner verify --verbose --print-certs FILE.apk` in Android Build Tools. Test the package on a clean install and over a suitable older version.
5. Tag the same sources as the published APK. Share the APK and its SHA-256 value in GitHub Releases.

**Signing continuity** — The prepared 1.0 APK uses the same development key as the private 2.4 package. The signing key is not in the repository. For long-term public distribution, sign the first public package with a key under your control. If you use a different key, you cannot update the old installation directly. Back up first. Android expects the same signature and an increasing `versionCode` on every update.

## GitHub Actions

The workflow runs Python tests, the translation check, and a debug build. It does not request a signing key or publish releases. Verify that the `.github` directory is included in the repository.
