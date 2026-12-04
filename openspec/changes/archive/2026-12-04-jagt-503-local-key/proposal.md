## Why
promptEval reads its rows through `assistant.local`, which reaches only a keyless endpoint, so a free keyed model such as
OpenRouter's cannot answer them and every promptEval run spends paid tokens.

## What Changes
- `orchestrator.assistant.local.apiKeyEnv` names the variable holding the local endpoint's key; its chat completions and
  its `/models` read send the value as a bearer token.
- `promptEval -PlocalApiKeyEnv=<NAME>` passes it.

## Impact
- `LocalModelProperties`, `OpenAiCompatibleModel`, `LocalModelReach`, `jagt.evals.gradle`, `jagt.desktop.yml.dist`.
