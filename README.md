# WeaselUI

WeaselUI is an agent-based chat and web research app for Android. Connect a model or create an agent that only searches the web. Android 8.0 and above is supported on ARM64, ARMv7, and x86_64.

> **Who developed this app?**
>
> The project's ideas, product decisions, and feature requests belong to the project owner. The project owner tested the app on their device, reported issues, and guided development. The original application code, interface, integrations, tests, and these documents for WeaselUI were prepared by OpenAI's AI coding assistant **ChatGPT / Codex**. The project owner does not present themselves as the author of this code.
>
> The app builds on the existing [Weasel Research](https://github.com/nullnode1/weasel-research) code and open-source libraries. Credit for these components belongs to their respective authors. [Sources and licenses](docs/SOURCES.md)
>
> The session label reported by the project owner is **GPT 6.3 Astra · Medium effort**. This label and effort level could not be independently verified.

## Screenshots

| Chat | Agents |
|:---:|:---:|
| <img src="images/image_1.jpg" alt="WeaselUI chat screen" width="200"> | <img src="images/image_3.jpg" alt="WeaselUI agents screen" width="200"> |

## Features

- **Library:** encrypted local originals, searchable files, multi-select and photo previews.
- **Diagrams:** inline SVG charts with a source toggle and copy button.

- **Agents and chat:** create multiple agents, each with its own name, photo, system prompt, model provider, and model ID.
- **Model-less web agent:** search with Automatic, Bing, Wikipedia, or Tavily without connecting a chat model.
- **Direct data queries:** weather via Open-Meteo and reference exchange rates via Frankfurter.
- **Web research tools:** page reading, news feeds, site search, Wikipedia, and source evaluation.
- **Rich responses:** Markdown tables, code blocks with copy support, and voice chat with speech recognition and text-to-speech.
- **Usage tracking:** per-agent token usage and optional cost estimates based on prices you enter.
- **Local memory:** short preferences stored on-device and shared with the selected model when relevant.
- **Encrypted keys:** API keys are stored on-device through Android Keystore (Vault).
- **Localization:** Turkish plus 19 translated languages.

## Requirements

- **Device:** Android 8.0 (API 26) or newer; ARM64, ARMv7, or x86_64.
- **Build:** JDK 17, Python 3.11, Android SDK Platform 35, Build Tools 35.0.0, and internet access. Gradle Wrapper 8.10.2 is included in the project.

## Getting started

**Upgrading from 1.0** — Version 1.0.2 uses a new signing key. Export your chats and project files before uninstalling 1.0. Removing the old app deletes its local data. The new version can import chat Markdown files, but the project workspace has been removed.

1. Install the APK from GitHub Releases or [build from source](docs/BUILD.md).
2. Open **Agents → Create agent** and enter a name. You can optionally choose a photo.
3. If **Model-less web search** is enabled, select a search engine and tap **Save and use**. Automatic, Bing, and Wikipedia do not require a model account. Tavily requires your own API key.
4. For chat and file operations, turn off the model-less option. Connect a provider, select it in the agent form, verify the model ID, and save the agent. The provider and model fields start empty; nothing is preselected.
5. Tap the name at the top of the chat to switch between saved agents.

## Privacy and security

Model-less searches also leave the device. Search queries are sent to the relevant service, and chats that use a model are sent to the selected provider. Read the [security and privacy notes](docs/SECURITY.md) before sending sensitive data. Do not publish API keys, private chats, access tokens, or working exploit details in public issues.

## Building and testing

Build a debug APK:

```sh
./gradlew :app:assembleDebug
```

Run the automated Python checks:

```sh
python -m pip install requests==2.34.2 beautifulsoup4==4.15.0
python scripts/check_locales.py
python -B tests/tool_test.py
```

See [Building and signing](docs/BUILD.md) for release instructions and [Testing](docs/TESTING.md) for the JVM test suites and the on-device release checklist. The GitHub Actions workflow in `.github/workflows/android.yml` runs the locale check, Python tests, and a debug build.

## Project layout

| Path | Contents |
|---|---|
| `app/src/main/java/app/weasel/` | Kotlin Android application |
| `app/src/main/python/` | Embedded Python tools |
| `app/src/main/assets/` | Provider registry, site catalog, prompts, and locale files |
| `docs/` | Documentation |
| `images/` | Screenshots used in the README |
| `scripts/` | Locale check and JVM test runner |
| `tests/` | Kotlin and Python test programs |

Application ID: `app.weasel.studio24` · Version: 1.0.2 (versionCode 24)

## Documentation

- [Usage and search options](docs/USAGE.md)
- [Building and signing](docs/BUILD.md)
- [Architecture and translations](docs/ARCHITECTURE.md)
- [Testing and release checklist](docs/TESTING.md)
- [Security and privacy](docs/SECURITY.md)
- [Sources and attribution](docs/SOURCES.md)
- [Changelog](docs/CHANGELOG.md)

## Contributing

Issues and pull requests are welcome. Do not include API keys, private chats, tokens, or exploit details in public reports. Keep the 19 locale files in sync and run `python scripts/check_locales.py` before submitting changes.

## License

[GNU GPL v3](LICENSE). Preserve the licenses of third-party components when redistributing: [Apache 2.0](APACHE-LICENSE), [jsoup](JSOUP-LICENSE), and [CommonMark](app/src/main/assets/commonmark-license.txt).
