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
