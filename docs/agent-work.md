# Agent work

[← practices](practices.md) · how a coding-agent session and its sub-agents spend tokens on a task, under the
[token line of First priority](../AGENTS.md#first-priority); each rule kept only with the measurement that proved it.

## Measure first

| rule | why |
|---|---|
| A task's weighted tokens are split by driver from the transcripts: cold start, reads, build waits, review and gates, rework, blocked, edits, delegation, shell | a cut is judged by its driver's share, never by feel |
| Weight: input 1, cache write 1.25 (5 min) or 2 (1 h), cache read 0.1, output 5, times the model's price | the bill's own ratios; raw token counts hide the cache |
| A cut is kept only if the median weighted tokens per finished task falls on the next tasks; else it is reverted | a rule in a brief is not a cut until the transcripts show it obeyed: one did not, three of five agents broke it |
| A timed run notes its power state, AC or battery and Low Power Mode (`pmset -g batt`, `pmset -g \| grep lowpowermode`), and is compared only with runs of the same state | across power states a timing measures the machine, not the change |

Measured over 120 finished tasks: shell commands 45 % of weighted tokens (file reads 56 % of that), delegation 12 %,
review and gates 12 %, build waits 11 %; implementing sub-agents 65 %, the main session 33 %.

## Proven cuts

| rule | measured why |
|---|---|
| A sub-agent runs every build in the foreground, with the shell tool's timeout above the build's ceiling, and never ends its turn while one runs | an ended turn hands the agent back unfinished; its resume rewrites the whole context into the cache |
| A building sub-agent is started in the foreground, its caller waiting | a background sub-agent's command is moved off after 180 s and the agent hands back; started in the foreground, two agents' builds of 208 s and 12 min finished with no hand-back |
| A sub-agent never re-reads the always-loaded rules file, and reads source by line range | the file is already its instructions; whole-file reads were most of the shell driver |

Both together: median weighted tokens per task 1.16 M before (120 tasks), 0.63 M after (four tasks).
Per changed line the median rose, 6.5 k to 16 k: a small diff still pays a fixed floor of about 0.4 M for cold start,
gate and review, the next driver to cut.

## Startup context

Every session and sub-agent pays its startup context as a cache write, then re-reads it on every call: measured over
one week, about a quarter of all spend. Before a long or unattended run, tune the project's agent settings first.

| rule | measured why |
|---|---|
| Measure the start: one one-word prompt on the light model, billed input plus cache write plus cache read | the number every cut below is judged by |
| Plugins the project never uses are off in its local settings | -2.9 K |
| Built-in tools the project never calls are denied | -3.6 K |
| MCP servers the project never calls are disabled per project, not only their tools denied | denying tools -5.7 K; their instructions still loaded until disabled, -3.5 K more |
| Never turn all remote connectors off with one switch | it also turned off tool deferral: every tool schema loaded in full, the start rose from 64.5 K to 81 K |
| Rules read only for one kind of work move from the always-loaded file into an on-demand skill, whole and unchanged | a skill costs its one-line description until used: -4.7 K, with the memory index cut to one short hook a line |

Together: 64.5 K to 43 K per start, on every session and sub-agent.

## Turns and loops

Measured over one week: 109 implementing sub-agents, 7,902 turns, 97 % of their tokens cache re-reads; 100 sessions.
Every call re-sends the whole context, so turns, not lines read, are the cost.

| rule | measured why |
|---|---|
| Independent reads go in one tool call, each a line range | a sub-agent's median context grew from 37 K to 143 K over a median of 64 turns |
| A red build is read from its summary in the run's own call, every failure fixed in one pass | 25 % of 1,302 builds went red; turns after the first red took 70 % of the tokens, an upper bound |
| Unattended work runs as a loop of fresh sessions taking backlog tasks in order | 16.5 M tokens per landed commit, against 78.6 M for sessions a human drove |
| The loop's status (budget, context, next tasks, launchable steps) is one call printing at most 15 lines | separate status calls were 35 % of the loop sessions' tokens |
| A standing instruction list keeps only what is in force, the rest moved to its home | 40 entries to 19 halved its share of every start |
| A cheaper-model helper is called only where it skips the caller's context | 10 % of all tokens in 1,168 calls, two of three handed back unanswered |

## Long runs

Measured over one week of 84 sessions, in which one lint task spent about 45 % of the weekly limit.

| rule | measured why |
|---|---|
| The planning session writes no code: every code change goes to a sub-agent on a light or mid model | the planning model wrote code at its own price |
| A sub-agent past 150 K context commits what is green and hands back its next step; a fresh one continues | 2,411 of 5,539 mid-model calls ran past 200 K, each re-reading the whole context |
| Build and lint output reach a sub-agent quiet or summarised, never whole | a full log is re-read on every later call |
| One lint rule's findings are fixed by one recipe, a script or an automated refactoring first, in one agent and one commit | fixed class by class, one rule took about 40 commits |
| A check a sub-agent turns red earns a rule line only when, on the lightest routed model, the brief with the line passes first time where it fails without, at fewer tokens | duplication and line length: the light model passed without the line, which cost 31 % more |
| Coding sub-agents run one at a time in the main checkout; parallel only where wall time is asked for | ~11.9 M tokens per agent alone or in parallel (109 agents); 13 % of parallel agents' tokens sat on branches that never landed |
| A task estimated past 10 % of a weekly limit runs a measured pilot on its smallest slice, then gets its own budget sized from it | the lint task ran its bulk with no pilot and no budget of its own |

## Model routing

Rules: [Deterministic beats judged](../openspec/specs/principles/spec.md#requirement-deterministic-beats-judged),
[model rung](../openspec/specs/principles/spec.md#requirement-a-model-rung-follows-fixed-facts-and-cost).

| rule | measured why |
|---|---|
| A procedure with one right answer is a script with exit codes; the model acts only on its exits | `ship` as prose stalled and lost its request URL ([0006](decisions/0006-the-machine-owns-every-move-a-model-only-judges.md)) |
| A rung is chosen from fixed facts of the work, never a model's reading; a model routes only what no fact decides | no figure yet |
| Work starts on the cheapest rung and climbs on a check's red: its own check, then effort, then the next model | no figure yet |
| A rung is kept only while its expected cost, fallback included, stays below the next rung's on recorded runs | the light-model rung was red on 4 of its last 5 recorded runs; the free-model reader took 10 % of all tokens, 2 of 3 calls failed (measurements 2026-12-14) |
| Context is cut before model price: a cheap model saves nothing re-reading a large context | half of task-session tokens were spent above 150 K context (JAGT-674) |

## Checkpoint after the context and model cuts

Round 1, `token-report --since 2026-12-23` (the day after the 2026-12-22 restart on the cut build), checked 2026-12-23; 60 tasks landed in the window.

| figure | baseline 2026-12-14 | round 1 | change |
|---|---|---|---|
| task sessions' first-call context, median | 94 K | 49 K (8 sessions) | −48 % |
| agent tokens per landed commit | ~11.5 M | ~7.4 M (estimate: sub-agent plus task-session tokens, 990 M, over 133 commits on `release`) | −35 % |

The goal, each figure 25 % below its baseline, holds. The median weighted tokens per finished task is unknown: the report prints no per-task median.
The commit figure is a mean, and the window and the baseline count agent tokens by slightly different sources.
