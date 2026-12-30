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

**Signing continuity** — WeaselUI 1.0.2 uses a new release key. It cannot be installed over the 1.0 build signed with the old key. Export chats and project files from the old app before uninstalling it. Uninstalling removes local data. Keep the release key private and use it with a higher version code for future updates.

## GitHub Actions

The workflow runs Python tests, the translation check, and a debug build. It does not request a signing key or publish releases. Verify that the `.github` directory is included in the repository.
