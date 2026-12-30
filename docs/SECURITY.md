# Security and privacy

Please report security issues through the private vulnerability reporting feature of the GitHub repository if it is enabled. If it is disabled, contact the repository owner privately. Do not put API keys, private chats, access tokens, or working exploit details in a public issue.

## Data flow

- The app can connect to custom model servers. Verify the server address and owner. API keys are stored on-device via Vault. Content sent to a provider is subject to that provider's terms.
- The web agent sends queries to search services. Visited sites can see your IP address. News, weather, and exchange-rate questions may be sent to the relevant data service. If you use Tavily, your query and Tavily key go to that service.
- Treat web data and model-generated code as untrusted input. Page content may contain false information or prompt-injection instructions.
- Speech recognition and text-to-speech depend on services on the device. They may use the network.
- Protect exported Markdown files and keep backups before uninstalling the app.

This release has not undergone an independent security audit.

Calendar entries are encrypted locally using the same Android Keystore as chat data. Notification content may appear on the device according to Android privacy settings. When a chat request creates a reminder the chat and calendar keep separate records. In automatic web mode, illustrated queries can send a public topic to Wikimedia Commons. Manual scheduling works without a model for alarms and reminders. Scheduling in chat uses the selected model. Task notifications may show the agent, task, time and a response preview.
