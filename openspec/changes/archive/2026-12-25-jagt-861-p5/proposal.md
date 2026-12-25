## Why

A misspelt key under `orchestrator` in `jagt.yml` was only noted at start, so a typo ran the default in silence. Each place reading a key by hand held its own idea of which keys exist.

## What Changes

- `ConfigSchema` derives the known keys from the record set: `ConfigFile`, each `@ConfigurationProperties` record at its prefix, and the hand-read top-level names of `spring-read-keys.txt`.
- An unknown key under `orchestrator` refuses the start, naming the key, the file and the nearest known key.
- `spring-read-keys.txt` holds only the keys no record holds; row `config-key-read-by-hand` ratchets it down.
- `RetiredKeys` keeps its own refusal with the new home; a retired key is not reported twice.
- A renamed key still notes once, until its drop release.
