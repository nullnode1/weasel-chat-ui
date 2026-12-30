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

- [ ] Select two photos, a PDF and a ZIP. Remove one, then send and reopen the chat.
- [ ] Search the library, select multiple files, save one and delete one. Check that the original remains outside the app.
- [ ] Check SVG preview, code toggle, copy and fallback on unsafe markup.

- [ ] On a clean install, create a web agent without defining a provider. Reopen the app and verify the saved selection.
- [ ] After saving a model connection, switch to the web agent. File and reasoning options should be hidden. No model request should be made in the usage screen.
- [ ] Try attaching a file and disabling web access with a model-backed agent.
- [ ] Check fallbacks when offline, when search is blocked, and when microphone permission is denied.
- [ ] Check that older chats appear in history and can be reopened.
- [ ] Try dark and light themes, large font size, right-to-left languages, and text-to-speech on a real device.
- [ ] Verify the signed APK. Do not add hidden files or keys to the release archive.

## Scheduling checks on device

- Schedule an alert two minutes ahead, lock the screen and verify the alert and snooze action.
- Check the exact alarm access and notification permission flows with each initially disabled.
- Change a future reminder, then cancel it. Verify that neither time produces a notification.
- Reboot and unlock before a future event. Check its notification.
- Start the stopwatch, leave the screen and verify elapsed time, pause, lap and reset.

## Build 23 device checks

- Select an agent. Send “Beş dk sonra Mustafa Kemal Atatürk'ü araştır”. Cancel once and confirm no event is added. Repeat and save. Verify the agent proposes the task via a tool call and defers the research until the scheduled time. Lock the phone, then check the notification and the new conversation. Check that the original chat was preserved.
- Schedule another task, turn off connectivity until after the scheduled time, then reconnect. Check for a single result. Delete a pending task and check it never runs.
- Confirm “Saat 10.35 e kendine gorev kue” asks for a task. Check that a reminder only notifies when due. Check manual entry and cancel the agent confirmation sheet without saving.
- With context enabled and automatic search, request a visual explanation and follow up with “Gerçek resimle anlat int den resim arat”. Check the subject on the Commons request. Disable history and verify that prior turns are omitted.
