## Why

The shipped `no-shared-kill.sh` refused a Gradle stop or a pattern kill of java or gradle only as a direct call. The same line behind `timeout`, `env`, a `VAR=` prefix, `gradle-slot` or `nice` still reached every build on the machine.

## What Changes

- `no-shared-kill.sh` reads the command word through the wrappers `timeout` (its `-k` and `-s` values), `env` (`-u`, `VAR=`), `VAR=`, `gradle-slot`, `nice`, `setsid`, `nohup`, `sudo`, `exec`, `eval`, `command` and `time`, and the text of `sh -c`.
- One tokenizer judges the Gradle stop, the pattern kill and the `$PPID` kill.

## Capabilities

### Modified Capabilities

- `guards`: one requirement added.

## Impact

`scripts/guards/no-shared-kill.sh`, its bats cases, `docs/rules/guards.md`.
