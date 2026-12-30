# Changelog

## 1.0.2

- Removed the Projects workspace. Existing chats are available in history.
- New agents start with model-less search disabled. Saved profiles keep their selection.
- Updated the About screen with version details and links.

- Provider and model fields no longer prefill default or example values; the user selects a provider and enters a model ID.
- Completed missing translations across all 19 locale files.
- Moved documentation into `docs/` and translated all documentation to English.

## 1.0 · 27 December 2026

Release prepared for the first public distribution. The previous private test package was displayed as 2.4. Android version code was increased from 16 to 17. The application ID did not change.

- Added a model-less web agent. Model provider, token, and cost fields are hidden for this agent.
- Removed unavailable search engines from the menu, site catalog, and Python tools. Old selections are interpreted automatically.
- File uploads are limited to agents that can use a model while web access is enabled.
- Added web agent, build, process status, and error strings to the 19 translation files.
- Moved agent profile rules into a separate Kotlin file.
