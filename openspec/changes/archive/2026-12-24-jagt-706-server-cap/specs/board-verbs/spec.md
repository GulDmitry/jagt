## MODIFIED Requirements

### Requirement: The head's role marks come from the roles
`/api/tasks` SHALL carry `chips` `{key, verb, kind, at, detail}` from `HeaderChips` beans, never a role's field.
`MasterChips` gives none without `roles/master`; `key` is a catalog word.
`kind` `NOTE`, `PAUSED` (you stopped it), `STALLED` (jagt did) or `BAD` draws `.chip`, `.chip.paused`, `.chip.stalled` or `.chip.bad`.
Its hover is `key.tip`, then `detail`; a `verb` makes it a button running it; the glance reads broken on `STALLED` or `BAD`.
#### Scenario: The Master acts, or is not installed
- **WHEN** the Master is installed and its mode is `act`
- **THEN** `chips` holds one `NOTE` entry without a verb, and the head shows its plain chip
- **WHEN** `roles/master` is absent **THEN** `chips` holds no Master entry and the head shows none
#### Scenario: Act stopped itself, the board is stopped
- **WHEN** three bad endings stopped act
- **THEN** `chips` holds a `STALLED` entry with verb `act`, drawn `.chip.stalled` `■`, and pressing its button runs `act`
- **WHEN** the human stopped the board
- **THEN** `chips` holds a `PAUSED` entry with verb `unstop` and the moment of the stop, installed Master or not, drawn `.chip.paused` `‖`
#### Scenario: A start a restart cut short
- **WHEN** `pending-starts.json` holds `ABC-42` and `tighten the parser`, and no task has that key
- **THEN** `chips` holds one `start-interrupted` entry, `BAD`, without a verb, its `detail` naming the key and the words, drawn `.chip.bad`
- **AND** the entry ends once `resume ABC-42` or `resume ABC-42 discard` ran, or a task `ABC-42` exists
#### Scenario: A start held for memory
- **WHEN** `pending-starts.json` holds `ABC-42` waiting for memory, and no task has that key
- **THEN** `chips` holds one `start-waiting` `NOTE`, no verb, not `start-interrupted`; its `detail` names key and reason; it ends once the start ran

### Requirement: Upgrade is offered while a newer verified release is kept
`upgrade`, a `GlobalCommand` declaring itself `available`, SHALL be listed only while the release check holds a kept, verified release
newer than the running one. Pressed, it points `current` at it. Started by the launcher (`JAGT_LAUNCHER` set), jagt then stops gracefully with
exit code 75 and replies `restarting on <v>`; otherwise nothing exits and the reply is `restart to run <v>`.
A refused switch is shown named. It replaces nothing on a card: no task owns it. The Master never presses it.
#### Scenario: A newer release is kept
- **WHEN** the release check has kept and verified a newer release
- **THEN** the palette and `help` list `upgrade`; with none kept they do not, and typed it is refused
#### Scenario: Upgrade is pressed, or refused
- **WHEN** the human runs `upgrade` for a kept `0.25.0` in a jagt the launcher started
- **THEN** `current` names `0.25.0`, the reply says `restarting on 0.25.0`, and jagt stops gracefully with exit code 75
- **AND** the launcher starts `0.25.0`
- **WHEN** the human runs `upgrade` for a kept `0.25.0` in a jagt the launcher did not start
- **THEN** `current` names `0.25.0`, jagt keeps running, the reply says `restart to run 0.25.0` and `upgrade` is no longer listed
- **WHEN** the kept jar no longer matches its checksum
- **THEN** `current` is unchanged, jagt keeps running and the reply names the refusal, `MISMATCH`
