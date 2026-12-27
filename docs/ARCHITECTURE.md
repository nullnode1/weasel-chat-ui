# Code structure

Android sources live under `app/src/main/java/app/weasel/`. The Android application ID differs from the Kotlin package name as a deliberate compatibility choice.

| File | Responsibility |
|---|---|
| Main.kt, Navigation.kt, Panels.kt | Screen lifecycle, navigation, sending messages |
| Studio.kt, AgentOptions.kt | Agent and project forms |
| AgentMode.kt | Profile type, engine name validation, and available modes |
| Research.kt, Queries.kt, News.kt | Search, source evaluation, model requests |
| Direct.kt, LinkPolicy.kt | Exchange rate and weather queries, link validation |
| Original.kt, python/mobile.py | Calls between Android and embedded Python |
| Planner.kt, Explorer.kt | Project tasks, file explorer, and editor |
| Bridge.kt, Transfer.kt, Artifacts.kt | Termux, data transfer, output files |
| Vault.kt, Personal.kt, Stats.kt | Local keys, preferences, usage |
| Conversation.kt, Speech.kt, VoiceBars.kt | Speech recognition, text-to-speech, voice indicator |

## Agent flow

If the profile's `webOnly` field is selected, provider and model are cleared on save. Automation is disabled. Unrecognized legacy engine names fall back to `auto`. Main initializes the Research object without a model. The research layer handles applicable direct API queries and web reading before a model request.

## Adding a language

The base Turkish row in `Languages.kt` must align with the columns of the other languages. Additional strings live in `app/src/main/assets/locale/1.json` through `19.json`. Keys are Turkish; values are in the target language. Do not change existing row numbers. For a new language, also check the greeting, voice tag, microphone language, and Python language lists. Run the locale test.
