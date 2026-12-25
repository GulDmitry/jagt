## Why

Twenty-one `jagt.yml` keys sat in `spring-read-keys.txt`, a second list beside the config records. The local file check did not look for unknown keys, so a misspelt key passed it and the start refused it.

## What Changes

- Seven records declare the twenty-one keys, so the records alone are the schema; `spring-read-keys.txt`, its reader and the row `config-key-read-by-hand` go.
- A key a class reads by hand and no record holds fails `ConfigReferenceTest`.
- `LocalConfigCheck` names an unknown key through `ConfigSchema`, the schema the start check uses; `localConfigCheck` runs on the assembly's class path to see every record.
- `ConfigSchema` drops a retired key itself, and `UnknownKey` words the sentence both checks print.
