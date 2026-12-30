# Testing

## Automated checks

Test sources live in `tests/`. Run from the repository root with Python 3.11:

```sh
python -m pip install requests==2.34.2 beautifulsoup4==4.15.0
python scripts/check_locales.py
python -B tests/tool_test.py
```

The locale check validates base row widths, keys across the 19 JSON files, empty values, and hard-coded Turkish menu labels. It does not measure translation quality or the language of model responses.

Kotlin checks are standalone JVM programs that do not require an Android emulator. Add the JAR containing the compiled app classes, org.json 20240303, jsoup 1.18.3, and the four CommonMark JARs from `app/build.gradle.kts` to `TEST_CP`. Kotlin 2.1.20, JDK 17+, and Bash are required.

```sh
TEST_CP="code.jar:json.jar:jsoup.jar:$(echo commonmark*.jar | tr ' ' ':')" bash scripts/jvm-tests.sh
```

## Pre-release on device

- [ ] On a clean install, create a web agent without defining a provider. Reopen the app and verify the saved selection.
- [ ] After saving a model connection, switch to the web agent. File and reasoning options should be hidden. No model request should be made in the usage screen.
- [ ] Try attaching a file and disabling web access with a model-backed agent.
- [ ] Check fallbacks when offline, when search is blocked, and when microphone permission is denied.
- [ ] Check that older chats appear in history and can be reopened.
- [ ] Try dark and light themes, large font size, right-to-left languages, and text-to-speech on a real device.
- [ ] Verify the signed APK. Do not add hidden files or keys to the release archive.
