# Defect investigation

[← testing](rules/testing.md) · [spec](../openspec/specs/spec-changes/spec.md)

Every task is reviewed against the architecture before it is created; every defect is also investigated.
A task's description carries `Spec`, `Kind`, `Holds` and `Terms`; a bug task also the other four.
A fix's commit carries `Kind`, `Holds` and the bug's four, one trailer each.
The task holds the heavy model's verdict before the fix is built.
A task that needs a new pattern, decision or term is not built: it stops, and the owner decides first.

| field | answers |
|-------|---------|
| `Spec` | the [`openspec/specs/`](../openspec/specs/README.md) requirement or the [decision](decisions/README.md) the task continues |
| `Kind` | the [`ARCHITECTURE.md`](../ARCHITECTURE.md#the-kinds) kind and sphere the task sits in |
| `Holds` | `today's architecture (<the existing mechanism it extends>)`; nothing else lets the task be built |
| `Terms` | the [glossary](rules/glossary.md) terms its text names, or `none`; never a new one |
| `Written` | the introducing sha |
| `Uncaught` | the missing layer, then why: `<layer> — <why>`, the layer one of the six below |
| `Unseen` | why nobody saw it running |
| `Prevents` | the fitness row, rule test, scenario or guard keeping the class from recurring |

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
Spec: <openspec/specs/<capability>/spec.md#<Requirement title> | docs/decisions/NNNN-<name>.md>
Kind: <kind>, <sphere>
Holds: today's architecture (<the existing mechanism it extends>)
Terms: <glossary terms | none>
Written: <sha>
Uncaught: <layer> — <why>
Unseen: <why>
Prevents: <row, test, scenario or guard>
```
