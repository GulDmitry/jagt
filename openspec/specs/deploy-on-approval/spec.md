# deploy-on-approval Specification

## Purpose
Holds how an approved request deploys itself once and how a human withholds a deploy; read before changing deploy.onApproval or a withheld action.

## Requirements

### Requirement: An approved request deploys itself when deploy.onApproval is on
With `deploy.onApproval` on, the reconcile job's deploy effect SHALL press the one `deploy` a human's press runs. It presses once per arrival
at `APPROVED`, every guard of that deploy holding. The history names `ActionOrigin.CODE_HOST` as who acted
([0201](../../../docs/decisions/0201-an-approved-request-deploys-itself-when-deploy-on-approval-is-on.md)).
It is `false` by default and `true` in `jagt.server.yml.dist`.

#### Scenario: An approved request on a server
- **WHEN** `deploy.onApproval` is on, no Master runs, and the code host approves ABC-42's request
- **THEN** ABC-42 is deployed and its deploy check runs
- **AND** its history names the code host as who deployed

#### Scenario: A request waits weeks for an approval
- **WHEN** ABC-42 is `REVIEWED` and weeks pass with no approval
- **THEN** it is read every 60 minutes without end, owned by CI, and asks no attention

#### Scenario: The switch is off
- **WHEN** `deploy.onApproval` is off, its default, and ABC-42 is `APPROVED`
- **THEN** it waits for a human's or the Master's `deploy`

#### Scenario: Someone deployed first
- **WHEN** a human or the Master deployed ABC-42 before the job read it
- **THEN** the job presses nothing

#### Scenario: The deploy is refused
- **WHEN** the deploy of an `APPROVED` ABC-42 is refused
- **THEN** one WARN `deploy on approval refused` carries the cause
- **AND** the job does not press again for that arrival

#### Scenario: The deploy conflicts
- **WHEN** the approved ABC-42's merge conflicts
- **THEN** it stands in `DEPLOY_CONFLICT` for a human

### Requirement: Deploy is offered only on an approved request when deploy.requireApproval is on
With `deploy.requireApproval` on, `FlowRules` SHALL offer `deploy` on a request only at `APPROVED`, never at `REVIEWED`.
The human, the Master in `act` and every surface are alike. A `deploy` press at `REVIEWED` SHALL be refused with
`ACTION_NOT_AVAILABLE` and a sentence naming `deploy.requireApproval`. `deploy.onApproval` is unchanged.
The key is `false` by default and `true` in `jagt.server.yml.dist`; `docs/configuration/reviews-notifications-board.md` describes it, off.

#### Scenario: A reviewed request is not deployable
- **WHEN** `deploy.requireApproval` is on and ABC-42 is `REVIEWED`
- **THEN** no `deploy` is offered on its card
- **AND** a `deploy` press (board, palette or MCP `deploy_task`) is refused naming `deploy.requireApproval`

#### Scenario: The host approves
- **WHEN** `deploy.requireApproval` is on and the code host approves ABC-42's request
- **THEN** `deploy` is offered on ABC-42
- **AND** with `deploy.onApproval` on it is pressed once

#### Scenario: The Master in act reads a reviewed request
- **WHEN** `deploy.requireApproval` is on, the Master runs in `act` and ABC-42 is `REVIEWED`
- **THEN** the Master does not deploy it
- **AND** the card is owned by CI, waiting on the host's approval, not by the Master

#### Scenario: The switch is off
- **WHEN** `deploy.requireApproval` is off, its default, and ABC-42 is `REVIEWED`
- **THEN** `deploy` is offered as before

#### Scenario: The server starter requires approval
- **WHEN** jagt starts from `jagt.server.yml.dist`
- **THEN** `deploy.requireApproval` is on
- **AND** from `jagt.desktop.yml.dist` or with no key it is off

### Requirement: The once-per-arrival guard survives a restart
The reconcile job's deploy effect SHALL record the arrival it pressed on the task, keyed by the arrival's status stamp, before it presses.
A restart SHALL NOT press the same arrival again; a new arrival at `APPROVED` carries a new stamp and is pressed once.
#### Scenario: A refused arrival after a restart
- **WHEN** the deploy of an `APPROVED` ABC-42 was refused and jagt restarts with ABC-42 still in the same arrival
- **THEN** the effect presses nothing for that arrival

### Requirement: Deploy waits for green checks on the head
At `REVIEWED` or `APPROVED`, `FlowRules` SHALL offer `deploy` only while the checks read green on the request's head, no read failing since
(`Facts.checksGreen`); a head listing no pipeline counts as green. A re-run or a failed read withdraws it until the next green read.
Until then the request is the host's turn (`Turns`); `MasterDeployJob` and the reconcile job's deploy effect wait, then press once per arrival.

#### Scenario: A re-run after green
- **WHEN** ABC-42 is `REVIEWED` or `APPROVED` and a read finds its checks running again
- **THEN** `deploy` is not offered until the next green read

#### Scenario: A failed read after green
- **WHEN** ABC-42 is `REVIEWED` or `APPROVED` and the read after its green cannot list the checks
- **THEN** `deploy` is not offered until the next green read

#### Scenario: Approved while the checks run
- **WHEN** the host approves ABC-42 while its checks run, with `deploy.onApproval` on or the Master in `act`
- **THEN** nothing is pressed until the checks read green; then `deploy` is pressed once

#### Scenario: A request with no pipeline
- **WHEN** the host lists no pipeline for ABC-42's head, which is `REVIEWED` or `APPROVED`
- **THEN** `deploy` is offered: nothing is left to wait for

### Requirement: A task's withheld action is refused on every path
One `CapabilityInterceptor` per withholdable action SHALL refuse it ahead of its capability while the task withholds it.
The human's verb, the Master in `act`, `deploy.onApproval` and any job cross that one gate
([0285](../../../docs/decisions/0285-a-guarantee-has-one-gate.md)). The refusal is a sentence: nothing is written, the task is not stopped.

#### Scenario: Deploy is withheld
- **WHEN** the human withholds `deploy` on ABC-42
- **THEN** the human's `deploy`, the Master in `act` and `deploy.onApproval` are each refused for ABC-42
- **AND** ABC-43, which withholds nothing, deploys as before

#### Scenario: The action is released
- **WHEN** the human releases `deploy` on ABC-42 **THEN** the next `deploy` runs

### Requirement: A task keeps what it withholds
A task SHALL keep a set of withheld `TaskAction`s, empty by default, in `state.json`.
`TaskAction.withholdable()` lists the offered actions, `DEPLOY` the first; no surface keeps a list.

#### Scenario: A restart
- **WHEN** jagt restarts while ABC-42 withholds `deploy` **THEN** ABC-42 still withholds it

### Requirement: A task whose next move is withheld waits for the human
A task whose next move is a withheld action SHALL have the human as owner (`Turns`).
The Master and `deploy.onApproval` press nothing, and the task is never stopped as failed.

#### Scenario: An approved task whose deploy is withheld
- **WHEN** ABC-42 is `APPROVED`, `deploy` is withheld and the Master acts or `deploy.onApproval` is on
- **THEN** ABC-42 waits with the human as owner; its status and stop are unchanged

### Requirement: A command withholds or releases an action
`withhold <ticket> [action]` and `withhold release <ticket> [action]` SHALL change the set, one `GlobalCommand` about one task.
An action not withholdable is refused naming the offered ones; the action may be left out where exactly one is offered.

#### Scenario: An action nobody may withhold
- **WHEN** the human types `withhold ABC-42 done` **THEN** it is refused naming `deploy`, and nothing is written

### Requirement: A withheld action is one mark on the card
A card with a withheld action SHALL wear one mark, whatever the action, its hover naming it; the legend has its row.
The withheld verb's own button shows it withheld. The card grows no taller.

#### Scenario: A withheld deploy
- **WHEN** ABC-42 withholds `deploy` **THEN** its card wears the mark, the hover names `deploy`, and the `deploy` button shows it withheld
- **WHEN** the human releases it **THEN** the mark goes
