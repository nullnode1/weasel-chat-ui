# Changelog

## 1.0.2 · build 24

- Removed fixed raster image upload quotas in the picker and library. Stream encrypted storage and model uploads.


## 1.0.2 · build 23

- Replaced chat keyword matching with agent scheduling tools. Kept manual calendar, alarm and stopwatch controls.
- Added localized task instructions, progress notifications and result previews.

## 1.0.2 · build 22

- Schedule a single agent task from Calendar or Turkish chat commands. Store the response in a separate conversation.
- Carry the active topic into image requests and short follow-ups.

## 1.0.2 · build 21

- Added calendar reminders, one-time alarms, stopwatch laps and Turkish scheduling commands.
- Updated library cards and icons, SVG and Markdown image rendering, and web tool parsing.
- Added a searchable local library, multi-file attachments, image previews, ZIP summaries and static SVG diagrams.
- Fixed mixed requests losing document text when images are attached.

## 1.0.2 · build 18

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
