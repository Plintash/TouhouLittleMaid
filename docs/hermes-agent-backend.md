# Hermes Agent Backend

This fork keeps the stock Touhou Little Maid OpenAI-compatible LLM path as the default.
`AIConfig.AgentBackendType=OPENAI` still sends the maid prompt to the configured LLM site,
serializes `ToolRegister` tools into the OpenAI `tools` field, and executes returned tool
calls through `LLMCallback.onFunctionCall`.

## Why `ask_hermes` is not enough

Using Hermes only as a late `ask_hermes` tool means the first model has already received
the high-priority maid persona prompt, selected the roleplay frame, and decided that
Hermes is just one optional tool. That adds latency and creates a semantic mismatch:
Hermes cannot participate in the initial agent decision before the persona/tool loop is
already committed.

## Current fork-level abstraction

The `ai.service.agent` package adds a small backend layer:

- `AgentBackendType.OPENAI`: default adapter that delegates to the existing `LLMSite.client()`.
- `AgentBackendType.HERMES`: early backend path that sends the same conversation directly
  to a local Hermes-compatible endpoint.
- `AgentRequest`: carries the existing `LLMCallback` and selected `LLMSite`.
- `AgentResponse`: reports whether the backend accepted dispatch; final responses still use
  the existing async callback flow.

The Hermes backend defaults to:

```toml
AgentBackendType = "OPENAI"
HermesAgentEndpoint = "http://127.0.0.1:8642/v1/chat/completions"
HermesAgentSessionId = "tlm-maid"
HermesAgentApiKey = ""
HermesAgentTimeout = 60
```

The built-in Hermes client only accepts `http` loopback endpoints. It does not read or log
API secrets unless `HermesAgentApiKey` is explicitly configured.

`HermesAgentSessionId` is sent as the `X-Hermes-Session-Id` request header when non-empty.
The backend does not send a JSON `session_id` body field for continuity, because Hermes API
Server's OpenAI-compatible `/v1/chat/completions` session continuity is header-driven.

`HermesAgentApiKey` is optional and defaults to blank. When set, the backend sends it as
`Authorization: Bearer <key>` so local Hermes API Server setups protected by
`API_SERVER_KEY` can be used. This value is stored in the NeoForge config file as plaintext,
so prefer binding Hermes to loopback and keep the file readable only by trusted local users.

## Tool behavior

Hermes receives the same OpenAI-compatible message payload shape and the same filtered
`ToolRegister` schemas as the stock OpenAI path. If Hermes returns OpenAI-style
`tool_calls`, TLM executes them through `LLMCallback.onFunctionCall`, then routes the next
tool-result turn back through the Hermes client.

If a Hermes server does not support OpenAI `tools`/`tool_calls`, do not enable
`AgentBackendType=HERMES` yet. The backend intentionally does not drop tools silently,
because doing so would break native TLM gameplay semantics.

## Next iteration hooks

- Add a server-safe config/UI surface for switching backends at runtime.
- Add a Hermes-specific protocol adapter if the sidecar grows beyond OpenAI-compatible
  `/v1/chat/completions`.
- Decide whether Hermes should receive additional structured maid/session metadata beyond
  `X-Hermes-Session-Id`.
- Broaden fake loopback coverage if Hermes adds streaming or non-OpenAI-compatible endpoints.
