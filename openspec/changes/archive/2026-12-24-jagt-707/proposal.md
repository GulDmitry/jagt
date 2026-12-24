## Why

A human cannot hold one task's deploy back from its card: the Master in `act` or `deploy.onApproval` deploys it once approved.

## What Changes

- A task keeps a set of withheld actions, empty by default, in `state.json`; `DEPLOY` is the first action offered.
- One interceptor per offered action refuses a withheld action on every path: the human's verb, the Master in `act`, `deploy.onApproval`, any job.
- A task whose next move is a withheld action waits with the human as owner, never stopped as failed.
- `withhold <ticket> <action>` and `withhold release <ticket> <action>` change the set; the offered list is read from `TaskAction`.
- The card wears one withheld mark, its hover naming the action; the withheld verb's own button shows it withheld.
- The requirements join `deploy-on-approval`: `task-flow`, `board-verbs` and `attention` stand at the 200-line page budget, and a new spec is past `spec-capabilities`.
