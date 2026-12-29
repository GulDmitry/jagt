# Defect investigation

[← testing](rules/testing.md) · [spec](../openspec/specs/spec-changes/spec.md)

Every task is reviewed against the architecture before it is created; every defect is also investigated.
A task's description carries `Spec`, `Kind`, `Holds` and `Terms`; a bug task also `Broken` and the other four,
and a priority by how often it meets the human first, then its harm.
A fix's commit carries `Class`, `Uncaught` and `Prevents`, one trailer each, and no other postmortem trailer is asked
([0317](decisions/0317-a-fix-commit-carries-class-uncaught-and-prevents.md)).
A bug's notes hold its plan before the fix is built: `Cause:` with each code site, `Plan:` with its steps, the heavy
model's verdict on them. `arch-review-before-board.sh` refuses a bug created without a field and one started without them.
A bug's notes also hold `Thin:` before its fix: `no`, or `yes <concept>; Structure: <single writer, typed table, derived value or
event log>` when its concept is in `harness/skills/refresh/defect-stats.sh --hotspots`; a thin-place bug gets that structural
analysis before its fix, and the guard refuses a start without the line.
A bug's notes also hold `Class:` (a row of backlog doc-5 "Classes", or `new <name>`) and
`Principle:` (a decision, a `P<n>` of its register, or `new <proposal>`, which the owner decides first).
A bug's notes also hold `Path:` (`happy regression`, `happy`, `error` or `edge`, then ` — <flow>`) and `Stand: yes — <the stand
case it adds>` or `Stand: no — <the suite and test that pin it>`: every defect is closed by a test that catches it again, a happy
path by a stand case, never a unit test alone ([0389](decisions/0389-a-happy-path-regression-is-closed-by-a-stand-case.md)).
Every started task's notes hold `Arch: P<n> applies`, `Arch: none applies` or `Arch: skipped <why>`.
Every started feature, enhancement or bug also holds `Failures` in its description, before its code
([0351](decisions/0351-a-task-writes-its-failure-cases-before-its-code.md)).
The walk reads the `Defect-family` share of the batch: over 20 % it names the top hotspot and its register proposal, and wave 1
holds no feature or enhancement but the structural task ([0350](decisions/0350-a-defect-share-over-a-fifth-puts-the-structural-task-first.md)).
Guards refuse a task started, and a fix committed without `Class`, `Uncaught` or `Prevents`.
A task that needs a new pattern, decision or term is not built: it stops, and the owner decides first.
A user's task session holds the same as lines of its `plan.md`: the spec requirement, and for a bug the module, the kind and whether the fix
stays in today's architecture, from the project's own specs and docs where it has them.

| field | answers |
|-------|---------|
| `Spec` | the [`openspec/specs/`](../openspec/specs/README.md) requirement or the [decision](decisions/README.md) the task continues |
| `Kind` | the [`ARCHITECTURE.md`](../ARCHITECTURE.md#the-kinds) kind and sphere the task sits in |
| `Holds` | `today's architecture (<the existing mechanism it extends>)`; nothing else lets the task be built |
| `Terms` | the [glossary](rules/glossary.md) terms its text names, or `none`; never a new one |
| `Failures` | feature, enhancement, bug: `WHEN <case> THEN <outcome> (openspec/specs/<capability>/spec.md#<Requirement>)`, one or more joined by `;`, written before the code |
| `Broken` | `spec gap: <requirement>` or `against spec: <requirement>`: the [spec](../openspec/specs/README.md) requirement the new rule belongs under, or the one the code broke |
| `Written` | the introducing sha |
| `Uncaught` | the missing layer, then why: `<layer> — <why>`, the layer one of the six below |
| `Unseen` | why nobody saw it running |
| `Prevents` | the fitness row, rule test, scenario or guard keeping the class from recurring; a repeat (its `Class` fixed within 14 days, or its `Written` itself a fix) names a fitness row, rule test or type, or says the class's register row is open with a proposal ([0308](decisions/0308-a-repeat-fix-of-a-class-closes-it-by-structure.md)) |

Uncaught layers:

| layer | missing |
|-------|---------|
| `no-scenario` | no spec scenario named the case |
| `scenario-unpinned` | a scenario existed, no test pinned it |
| `test-faked-seam` | a test existed, its fake hid the real seam |
| `fitness-blind` | no fitness row or rule test covers the class |
| `review-missed` | the review read the code and passed it |
| `eval-missed` | no eval case held the prompt or model behaviour |

Verdict, one of: the fix holds; a test layer is missing, which; the architecture has a hole, and the task stops for the owner.

```
Spec: <openspec/specs/<capability>/spec.md#<Requirement title> | docs/decisions/NNNN-<name>.md, linked by a spec>
Kind: <kind>, <sphere>
Holds: today's architecture (<the existing mechanism it extends>)
Terms: <glossary terms | none>
Failures: <WHEN <case> THEN <outcome> (openspec/specs/<capability>/spec.md#<Requirement>); ...>
Broken: <spec gap | against spec>: openspec/specs/<capability>/spec.md#<Requirement title>
Written: <sha>
Uncaught: <layer> — <why>
Unseen: <why>
Prevents: <row, test, scenario or guard>
```
