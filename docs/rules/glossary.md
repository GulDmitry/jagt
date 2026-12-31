# A name from a discipline is that discipline's term

[← AGENTS.md](../../AGENTS.md) · [the board's terms](glossary/board.md) · [notification terms](glossary/notifications.md)

- Where jagt implements a body of knowledge, every type, method, doc, spec, prompt and log key uses its term.
  Each term has one definition, below; jagt never coins a synonym.
- A new term is the owner's; it enters its table in the commit that first names it; a table lists only terms jagt uses.
- A concept its source has no word for is marked *jagt's own* and never reuses a source's word with another meaning.
- Review asks of every new name: has its discipline a word for it already.

## Statecharts

Sources: Harel, *Statecharts: A Visual Formalism for Complex Systems* (1987); W3C SCXML (2015); OMG UML 2.5.1, state machines.

| term | definition |
|------|------------|
| statechart | the states, transitions and data model of one machine, stepped by events |
| state | a situation in which the machine waits for an event |
| atomic / compound state | a state with no child states / one with child states, exactly one of which is active while it is |
| parallel state | a state whose child regions are all active at once |
| orthogonal region | one of a parallel state's independent children |
| initial pseudostate | the default child a compound state enters |
| final state | a state whose entry completes its parent and raises a completion event |
| history pseudostate | re-enters a compound state's last active child (shallow) or descendants (deep) |
| choice pseudostate | a branch whose guards are evaluated when it is reached |
| transition | a move from a source state to a target state, taken on a trigger when its guard holds |
| trigger | the event a transition waits for; a transition without one is eventless |
| guard | a condition that must hold for a transition to be taken |
| action | an effect run on entry, on exit or by a transition |
| do-activity | work that runs for as long as a state is active |
| external / internal transition | one that exits its source and enters its target, even when they are one state / one that runs its actions and neither exits nor enters its source |
| configuration | the set of states active at one moment |
| microstep / macrostep | the execution of one set of enabled transitions / the microsteps one external event causes, internal events included, until none is enabled |
| internal event | an event raised by an action, processed before the next external event |
| In() predicate | a guard reading whether another state is active |
| data model | the data beside the configuration that guards and actions read |
| datum | one named value of the data model, computed once per macrostep |
| observation | *jagt's own*: a fact the chart reads from outside, typed, naming its coverage, with an unread variant ([0291](../decisions/0291-every-fact-the-chart-reads-is-a-typed-observation.md)); a port read answers it as a `Reading`: read, unreadable, refused or gone ([0361](../decisions/0361-a-port-read-answers-a-reading.md)) |
| coverage | *jagt's own*: what an observation saw of what its source holds, counted in pieces; a read short of the whole is read again |

## Fitness functions

Sources: Ford, Parsons, Kua, Sadalage, *Building Evolutionary Architectures*, 2nd ed. (2022); ISO/IEC 25010, 25012.

| term | definition |
|------|------------|
| fitness function | any mechanism that provides an objective integrity assessment of some architectural characteristic(s) |
| architectural characteristic | a quality the architecture must keep; ISO/IEC 25010 names them as characteristic and subcharacteristic |
| atomic / holistic · triggered / continual / temporal · static / dynamic · automated / manual · intentional / emergent | the function runs against one context / against a shared context of several · on an event / constantly / on a schedule · its threshold is fixed / shifts with context · a machine runs it / a person does · defined at the start / found as the system evolves |
| ratchet | *jagt's own*: a counted threshold that only falls ([0176](../decisions/0176-every-kind-has-a-ceiling.md)) |
| reach | *jagt's own*: whether a fitness function is `generic`, shipped in the library's `defaults.yml`, or `project`, declared or coded by the project |
| declared / coded fitness function | *jagt's own*: one entry of `fitness.yml`, measured by an engine / one a project writes as a Java class implementing `Fitness`, found by id |
| engine | *jagt's own*: the code that measures every declared fitness function of one kind, such as ArchUnit or file scanning |
| measurement | *jagt's own*: the value and the items a fitness function yields |
| threshold | *jagt's own*: the number and the direction, `max` or `min`, a measurement is held to |
| governs | *jagt's own*: what a fitness function guards, from the closed list of [0209](../decisions/0209-one-fitness-yml-declares-every-fitness-function-in-a-reserved-tree.md) |
| dimension | *jagt's own*: one of the reserved tree's four top sections, technical, data, security and operational |
| section | *jagt's own*: a place in the reserved tree, `dimension.characteristic.subcharacteristic`, where a fitness function sits |
| block | *jagt's own*: a part of the reserved tree, from the whole of it down to one subcharacteristic |
| module | *jagt's own*: a Gradle module declared under `project.modules` of `fitness.yml` |
| exposed package | *jagt's own*: a package of a module that other modules may reference; the rest is the module's inside ([0211](../decisions/0211-a-module-is-reached-only-through-its-exposed-packages.md)) |
| report | *jagt's own*: a fitness function's id, value, threshold with its direction and every item, printed when it fails |

## Ports, adapters and bounded contexts

Sources: Cockburn, *Hexagonal Architecture* (2005); Evans, *Domain-Driven Design* (2003).

| term | definition |
|------|------------|
| port | an interface the application defines for a conversation with the outside |
| adapter | the code that converts between a port and one technology |
| ring | *jagt's own*: a Gradle module or package set at one distance from the centre ([`ARCHITECTURE.md`](../../ARCHITECTURE.md#the-rings)) |
| bounded context | a boundary inside which one model and its words hold |
| published language | a documented language through which contexts exchange messages |
| anti-corruption layer | a translation layer that keeps one context's model out of another's |
| home | *jagt's own*: one entry of `project.contexts` of `fitness.yml`, owning package patterns: a bounded context, technical layer, plug-in family or the shared kernel ([0391](../decisions/0391-the-code-is-divided-into-homes-declared-in-fitness-yml.md)) |
| technical layer | *jagt's own*: a home holding no task rule: drivers, host, configuration or build-time code |
| plug-in family | *jagt's own*: a home of interchangeable implementations of one core contract, such as roles, trackers or terminals |

## Sagas and control loops

Sources: Garcia-Molina, Salem, *Sagas* (1987); the Kubernetes controller pattern.

| term | definition |
|------|------------|
| saga | a long-lived transaction as a sequence of steps, each with a compensating step that undoes it |
| reconciler | a control loop that reads the stored state each tick and alone decides the next move toward the goal; `supervisor` is `port/host/Supervisor`'s ([0260](../decisions/0260-one-reconciler-owns-the-progress-of-every-in-flight-step.md)) |
| part | *jagt's own*: one repository's slice of a task, an item of the plan's `## Parts` block, run by one session on the task's one card ([0324](../decisions/0324-a-task-larger-than-one-session-is-composed-of-parts.md)) |

## Reach checks

Source: *jagt's own*, from [0022](../decisions/0022-the-resume-rebase-is-the-one-rewrite-and-the-guard-is-a-guardrail.md);
[`guards`](guards.md) lists each. "Guard" alone is the statechart's, never a name for these.

| term | definition |
|------|------------|
| boundary | *jagt's own*: a check that allows only what it lists and refuses the rest |
| guardrail | *jagt's own*: a check that refuses only what it lists and allows the rest |
| precondition | a condition a capability's action must meet before it runs; refusing it is the interceptor's |
