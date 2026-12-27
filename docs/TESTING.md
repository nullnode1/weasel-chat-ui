# Testing

## Automated checks

Test sources live in `tests/`. Run from the repository root with Python 3.11:

```sh
python -m pip install requests==2.34.2 beautifulsoup4==4.15.0
python scripts/check_locales.py
python -B tests/tool_test.py
python -B tests/preview_test.py
```

The locale check validates base row widths, keys across the 19 JSON files, empty values, and hard-coded Turkish menu labels. It does not measure translation quality or the language of model responses.

Kotlin checks are standalone JVM programs that do not require an Android emulator. Add the JAR containing the compiled app classes, org.json 20240303, jsoup 1.18.3, and the four CommonMark JARs from `app/build.gradle.kts` to `TEST_CP`. Kotlin 2.1.20, JDK 17+, Python 3, Bash, and a C compiler are required. The transfer test compiles a small sample C program.

```sh
TEST_CP="code.jar:json.jar:jsoup.jar:$(echo commonmark*.jar | tr ' ' ':')" bash scripts/jvm-tests.sh
```

## Pre-release on device

- [ ] On a clean install, create a web agent without defining a provider. Reopen the app and verify the saved selection.
- [ ] After saving a model connection, switch to the web agent. File and reasoning options should be hidden. No model request should be made in the usage screen.
- [ ] Try attaching a file and disabling web access with a model-backed agent.
- [ ] Check fallbacks when offline, when search is blocked, and when microphone permission is denied.
- [ ] Back up the project as ZIP. Check files after updating with a test package compatible with the old 2.4 signature.
- [ ] Try dark and light themes, large font size, right-to-left languages, and text-to-speech on a real device.
- [ ] Verify the signed APK. Do not add hidden files or keys to the release archive.

## Checks performed for 1.0

`:app:assembleDebug` and `:app:packageRelease` completed successfully with Gradle 8.10.2, JDK 21, and Android SDK 35. Seven JVM test programs, Python tool and preview tests, and the locale check passed. For JVM tests, the `app/build/tmp/kotlin-classes/debug` directory can be used instead of the app JAR. Deprecated API warnings should be addressed before moving to Gradle 9. Real-device checks must still be performed separately.
