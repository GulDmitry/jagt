## MODIFIED Requirements

### Requirement: A repeated failure lifts on the next tier
`lift` is a stopped card's only lift verb. On an UNCHANGED_FAILURE stop it SHALL start the session again
on the next model of `agent.tiers`, the work carried over. Any other stop, and the last tier, lift as before.
The Master's `lift` is the same verb; nothing lifts on a tier unasked.
A repeated failure naming files the task changed none of SHALL stop on BASE_RED instead, which lifts on its own tier.
#### Scenario: A red base is named on the stop
- **WHEN** ABC-42's verification fails again in `src/Base.ts`, which its diff does not hold
- **THEN** the stop is BASE_RED, its evidence lists `src/Base.ts`, and its advice is to wait until the base compiles
