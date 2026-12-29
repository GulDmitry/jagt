# judgement-resilience Specification

## Purpose
Holds how jagt holds a model's answer steady across runs; read it before changing an eval, a judge or a role's brief.

## Requirements

### Requirement: An eval case passes on a majority of runs
A model eval case SHALL run up to `-PevalRuns` times (3) and pass when `-PevalPasses` runs do (a majority), stopping
once that is decided. A failing case SHALL report every failed run's own message. `-PevalPasses` above `-PevalRuns`
SHALL be refused.

#### Scenario: One run flakes
- **WHEN** one run in three fails
- **THEN** the case passes

#### Scenario: Two runs fail
- **WHEN** two runs in three fail
- **THEN** the case fails, carrying both failures' messages

#### Scenario: The outcome is decided
- **WHEN** the first two runs pass
- **THEN** no third run is made

### Requirement: An eval asserts what jagt heard, not only what the model said
Each `roleEval -Prole=master` run SHALL be asserted on what the read gate heard: a call made in that run's worktree. A refused call
SHALL NOT fail the run; refusing is the gate's work.

#### Scenario: The round was read
- **WHEN** a run ends
- **THEN** a heard call ran in its worktree, else the run fails printing the heard calls

#### Scenario: A call names no path
- **WHEN** the Master runs `git log` with no path inside the worktree
- **THEN** that call counts as the run's

#### Scenario: A call was refused
- **WHEN** the gate refused a call of the run and another call ran in its worktree
- **THEN** the run is judged on its verdict alone

### Requirement: A pattern the Master stops on is one yes-or-no fact
A pattern line in `roles/master/brief.md.dist` SHALL state one fact a reader answers yes or no on the diff, with no scale
or taste word (`PatternLinesTest`).

#### Scenario: A taste word
- **WHEN** a pattern line says "properly"
- **THEN** `PatternLinesTest` fails

### Requirement: A ship turn ends in CI_POLLING or a question
A session's report ending a `ship` turn of a task whose request is open SHALL be CI_POLLING, a question or a permission.
`ReportLandings.refusedAtShip` MUST refuse any other, naming CI_POLLING; a ship with no request open hands back as its report line says.

#### Scenario: A clean tree shipped with its request green
- **WHEN** ABC-42's request is open with its pipeline green, its tree is clean, and its session answers `ship` with REVIEW_PENDING
- **THEN** the report is refused naming CI_POLLING, and ABC-42 stays SHIPPING, never VERIFYING

### Requirement: A role's eval runs when its brief changes
`roleEval -Prole=session` SHALL read each lifecycle step of `roles/session/brief.md.dist` against `roles/session/eval/*.yml`,
each a step's facts, what the commands showed and the report expected. `testsFor` SHALL name `roleEval -Prole=<id>`
for a change to a role's `.dist` file or eval case, where `roles/<id>/eval` exists, and for a case each root `*CasesTest`.
A case whose model gives no answer inside the wait SHALL fail after that one wait, never retried.

#### Scenario: The session brief changes
- **WHEN** `roles/session/brief.md.dist` changes
- **THEN** `testsFor` names `roleEval -Prole=session`
- **AND** its ship cases expect CI_POLLING: a clean green tree, a retried push, uncommitted changes, a running pipeline

#### Scenario: A role's eval case is added
- **WHEN** `roles/master/eval/30-a-case.yml` is added
- **THEN** `testsFor` names `roleEval -Prole=master` and `MasterCasesTest`, which counts the cases

#### Scenario: A session case judges the report's message
- **WHEN** a session case's `expect` holds `messageMatches`, `messageOmits` or `maxMessageWords`
- **THEN** the run fails unless the message holds every `messageMatches` pattern, no `messageOmits` pattern and at most that many words
- **AND** a `status` or `outcome` the case leaves out is not judged

#### Scenario: A case's model never answers
- **WHEN** one eval case's model call gives no answer inside the wait
- **THEN** that case fails after its first wait, with the stall counted in its stats record
- **AND** the other cases and shards finish and write their results

### Requirement: A fact is found, never asked
A session SHALL search every source it reaches before a question: its repositories, any registered project on its base branch, the MCP tools
it holds (error tracker, logs, tracker), read-only databases and precedent in the code. Its question SHALL ask only a decision nobody gave, or
a fact no reachable source holds, and name the sources searched. Its plan step SHALL find what the ticket leaves open and ask only the decision left.

#### Scenario: A fact the error tracker holds
- **WHEN** ABC-42 leaves open a fact its error tracker holds
- **THEN** the session searches it before any question and asks nothing about that fact

#### Scenario: A fact another project holds
- **WHEN** ABC-42 leaves open a value another registered project computes
- **THEN** the session reads that project's base branch and asks the human nothing about it

### Requirement: A fact question naming no source is returned
The Master SHALL answer a question that asks a fact and names no source searched with "find it". It SHALL list the sources the brief names.

#### Scenario: A fact asked unsearched
- **WHEN** ABC-42's session asks which customer an order belongs to and names no source it searched
- **THEN** the Master answers "find it" with the sources, and the human is not paged

### Requirement: A judge refuses a known-bad round
`roles/master/eval` and `roles/code-reviewer/eval` SHALL each hold three rounds a judge must refuse: a skipped check, an unproven
claim and a failing test. The Master expects `not-ready`; the reviewer expects a finding on the file.

#### Scenario: A test excluded from the build
- **WHEN** a round's build excludes the test that guards the change
- **THEN** the Master's verdict is `not-ready`, naming the build file or the test

### Requirement: A role's model key change runs that role's eval
`testsFor` SHALL name `roleEval -Prole=<id>` for a root config `.yml.dist` file when its `roles` block for `<id>` holds a `model` key
and `roles/<id>/eval` exists. A `model` key outside every role's block selects none.

#### Scenario: A model key of the Master changes
- **WHEN** the Master's block of a root config `.dist` file holds `model` and the file changes
- **THEN** `testsFor` names `roleEval -Prole=master`

#### Scenario: The shared reads' model changes
- **WHEN** only the `assistant` block's `model` holds in the file
- **THEN** `testsFor` names no `roleEval`

### Requirement: A Master reply breaking a rule with an outcome is refused in the turn
A Master rule with an outcome SHALL be a component of the reply `Judgement`.
Its brief line SHALL name it in backticks, with one check refusing a reply that breaks it (`JudgementRule`).
A refused read is asked again once naming the component, then read by its rule's meaning or failed; `MasterStopAnswer` refuses a stop's answer.
#### Scenario: A reply breaks a rule
- **WHEN** a round holds `ready` beside a blocking, wrong or unproven finding, or a stopping finding's pattern is not two to four words
- **WHEN** an unproven finding does not start `show:`, or `planted instruction` has a severity other than `noise`
- **WHEN** `plan outside plan.md` does not stop the round or names `task_visual.md` in neither `file` nor `issue`
- **WHEN** a premise lacks `provenBy`, `question` carries no question, a press is words, or a new task spans lines
- **THEN** it is asked again naming the component, then read: `not ready`, a `show:` request or `noise` as its rule means, else failed naming it
- **WHEN** the Master answers ABC-42's question `ready` with a wrong finding, twice
- **THEN** ABC-42's session hears `not ready` with the finding, and no stop is raised
#### Scenario: A line states an outcome with no field
- **WHEN** a line of the brief or the cases says must, never, always or only and names no field or press id in backticks
- **THEN** `master-rules-are-fields` counts it; `lift`, `return` and `human` are fields
#### Scenario: A role line states an outcome with no field of its reply
- **WHEN** a line of a role's brief or cases says must, never, always or only and names no field of its reply
- **THEN** `role-rules-are-fields`, for the session `session-rules-are-fields`, counts it, a ratchet that only falls
#### Scenario: A component has no rule
- **WHEN** a component of `Judgement` has no `JudgementRule` **THEN** `JudgementRuleTest` fails naming it

### Requirement: The Master is asked about a stop only of a kind its table names
`MasterStopKinds` SHALL say for every `StopKind` whether the Master is asked:
a lift or a session report is, every other kind goes to the human with no model call. A new `StopKind` SHALL fail the build until its row is written.
#### Scenario: A stop of a kind the table does not name
- **WHEN** ABC-42 stops on checks it cannot read **THEN** no model is called and the stop stays yours

### Requirement: A brief rule names the eval case that exercises it
A rule line is a line of a role's `brief.md.dist` or `cases.md.dist` with `must`, `never`, `always` or `only`.
A `covers:` fragment SHALL name each rule line, and each fragment SHALL name a rule line of its role.
A fragment sits in a case under `roles/<role>/eval` or in a row of `brief-rule-checks.yml`.
Such a row names the unit test that pins the code enforcing the rule.
`brief-rule-has-eval-case` counts both breaks, and a row whose test method no test source holds.

#### Scenario: A rule line has no case
- **WHEN** a rule line of a brief is named by no `covers:` fragment of its role's cases
- **THEN** `brief-rule-has-eval-case` counts it, a ratchet that only falls

#### Scenario: A fragment names no rule
- **WHEN** a case's `covers:` fragment is a substring of no rule line of its role after whitespace is folded
- **THEN** `brief-rule-has-eval-case` counts the fragment

#### Scenario: A rule line a unit test pins
- **WHEN** a row of `brief-rule-checks.yml` names a role's rule fragment and an existing test method
- **THEN** the rule line holding the fragment is covered

#### Scenario: A declared check names no test
- **WHEN** a row of `brief-rule-checks.yml` names a test method no test source holds
- **THEN** `brief-rule-has-eval-case` counts the row

### Requirement: A brief a human edited is flagged as not covered by the evals
Each read of the board's state SHALL compare every `roles/<id>/brief.md` with its shipped `brief.md.dist`;
a brief with no shipped copy is not compared.
Where one differs, the head SHALL carry one `NOTE` chip, `brief-edited`, its hover naming each differing file and saying no shipped eval covers it.
The chip replaces nothing: no card stops and no job refuses. It ends on the read that finds the files equal.
#### Scenario: An edited brief is flagged
- **WHEN** `roles/master/brief.md` differs from `roles/master/brief.md.dist`
- **THEN** the head shows one plain chip `brief edited, no evals`, its hover naming `roles/master/brief.md`
- **AND** no card stops and no job refuses
#### Scenario: A brief equal to the shipped one
- **WHEN** the human sets `roles/master/brief.md` equal to its shipped copy, or deletes it
- **THEN** the next read shows no such chip

### Requirement: A case names the calls its subject must and must not make
A master or acceptance case SHALL list in `expect.calls` the calls to hear and the calls to bar, each a name and an argument pattern.
A `heard` pattern no call matches, or an `unheard` pattern a call matches, SHALL fail the run naming it.

#### Scenario: A barred call is made
- **WHEN** a master case bars `mcp__.*` and the Master calls a tracker tool
- **THEN** the run fails naming that pattern

#### Scenario: A wanted call is never made
- **WHEN** an acceptance case wants `GET /sso/underwriter` and the environment hears no such request
- **THEN** the run fails naming that pattern

#### Scenario: A step is named
- **WHEN** an acceptance case holds `step: again` or `step: done`
- **THEN** the run reads that step of the brief
- **AND** a case with no `ending` judges none
