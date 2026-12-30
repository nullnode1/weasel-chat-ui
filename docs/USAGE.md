# Agents and chat

## Search without a model

New agents start with this option off. To search without a model, turn on **Model-less web search** in the agent profile. Even if you have a saved provider, this agent does not call a chat model. Web search lists results. Deep research tries to read the first three sources. No model summary is generated. Sources may appear in their own language.

| Selection | Behavior |
|---|---|
| Automatic | Bing search, news feeds for suitable questions, and Wikipedia when needed |
| Bing | Bing web results and RSS support |
| Wikipedia | Encyclopedia search |
| Tavily | Basic search with the key entered in the agent profile. Service quota applies. |
| Off | Disables web tools for model-backed agents only |

For example, type “How much is 100 dollars in TRY?” or “Ankara weather”. For suitable queries, the app uses the Frankfurter or Open-Meteo service. Rates are dated reference values. Bank buy and sell rates may differ. Search results may still appear when there is a connection problem. The search service may ask for verification, and some sites may not return content.

## Chat with a model

Turn off the model-less option. Verify the provider, server address, and model ID. Edit the system prompt and research limit in the agent profile. One million tokens is the upper limit of the setting field. The provider's limits apply. For cost estimates, enter separate USD prices per million input and output tokens.

## Files and diagrams

Open **+ → Library** or use **Library** in the sidebar. Pick files from the device with **Upload file** or **Upload image**. Each successful import saves an encrypted copy on this device, even if you remove the attachment before sending. Tap a file to inspect or save its original. Select checkboxes and tap **Add** to reuse several files. The trash button removes the local copy and preview. The original on your device, message text including filenames and any copies sent to providers remain. Deleting chats does not clear the library.

Raster photos have no fixed app count or file-size quota. Encrypted originals are kept in the library. Photos are decoded one at a time and sent as JPEGs, downsampled when needed for device memory. Other files, including SVG documents, retain the six-file, 10 MiB per file and 60,000 total text character limits. Vision support varies by provider. ZIP processing reads at most 250 entries and 12 MB of uncompressed data. The model gets a limited listing and UTF-8 excerpts. Archives are never extracted to disk or executed. Markdown chat exports contain attachment names only.

Ask for a chart in a fenced SVG block. Use a viewBox, a white background, text and simple vector shapes. Tap the SVG header to switch between preview and source, or tap the diagram for a larger scrollable view. Unsupported diagrams display as code.

The library uses the same two-column layout as Agents. Tap a card for a preview or tick files and use the top button to attach them. Removing an attachment from a draft leaves the library copy intact.

Markdown images use direct public HTTPS URLs. In a new web-enabled model reply, up to five previews load automatically. Loading an image contacts its host. Older chats, file-based replies and web-disabled agents show a tap-to-load option unless the image is already in memory. Remote images are not added to the file library.

## Calendar, alarms and stopwatch

Use the sidebar to open Calendar, Alarm or Stopwatch. Tap the date or time on a new reminder to change it, then save. Tapping an existing entry opens its editor and delete action. A dot marks a day with entries. Dates use the device time zone. These entries are local to WeaselUI and independent of chat deletion.

Manual controls remain available. In chat the agent can call schedule_event in the language of the conversation. Scheduling requires a model and a text or voice message without attachments. Check the date and time in the editor, then save. If the time is missing, choose it in the editor. A clock time without a date uses the next occurrence. Before automatic lookups a routing call may consume additional tokens.

Enable notifications and allow exact alarms when prompted. Return to the editor and tap Save. Reminders can be delayed without exact alarm access. Alarms use the system alarm notification channel and repeat their alert for up to two minutes, subject to device settings. Use the notification to dismiss or snooze for five minutes. This app does not override Do Not Disturb or present a full-screen wake-up screen. Restarting the phone restores future scheduled entries after unlock. Force-stopping the app can prevent delivery until it is reopened.

The stopwatch tracks elapsed time while the screen is closed, supports pause/resume and 100 laps. A running segment ends on device reboot. Pause before rebooting to retain elapsed time.

## Scheduled agent tasks

Select an agent and type “Beş dk sonra Mustafa Kemal Atatürk’ü araştır” or open Takvim → Ajan görevi. Check the instruction, time and agent, then save. The editor also handles incomplete requests such as “Saat 10.35 e kendine gorev kue”. Fill in the task before saving. Delete pending tasks in the calendar to cancel. A reminder only sends a notification.

The device queues the instruction for the selected agent when the time arrives. A network connection is required. System scheduling and power restrictions can delay work. The agent uses its settings at execution time and may incur provider charges. Only the task text is passed as the new question. The result is a separate chat accessible through history or the notification. Deleting a chat does not cancel calendar tasks.

For contextual picture searches, enable conversation history and use automatic search or Wikipedia with web access. Relevant public search terms can be derived from previous questions. Wikimedia Commons results depend on availability and may include illustrations.
