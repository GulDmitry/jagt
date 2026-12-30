# Test suites

[← testing](testing.md)

| tier ([`ci`](ci.md)) | suites | command | red means |
|---|---|---|---|
| T0 edit loop | targeted tests, mutants on the diff; `-Pquick`, the turbo pace, drops properties, JaCoCo and mutants | `./gradlew -q testsFor`, `pitestDiff` | fix before the commit |
| T1 local gate = T2 pull request | `test` (rules, ArchUnit, budgets, jqwik 50 tries, 0.80 line coverage per module), `boardTest`, `e2eTest`, `linuxDriverTest`, `guardsTest`, `standTest -Pmodelfree` on compose, `installTest` | `ci-local.sh`, jobs by name | local: fix before the push; CI: a divergence |
| T3 main | none: publish what T2 proved | `release` job | a publish failure |
| T4 nightly | `standTest -Pmodelfree -Pengine=kind`, repeated and cold runs, jqwik at high tries, install on the real feed, live scans (per push only on a dependency diff; locally also each base image, when `base/` changed) | `ci-local.sh nightly` (or one `nightly-<job>`), which is `nightly.yml`: `gateStand` x3 on compose and kind, `gateRepeat` (`e2eTest` x5), `gateProperties` (1000 tries), `gateScan`, install on the real feed | an issue opens |
| T5 weekly | `standTest` live, `promptEval`, `roleEval -Prole=master`, `docsEval`, base images, Scorecard; jqwik at 200 tries (`-PjqwikTries`) | locally: docker, an agent login, tokens | weekly |

Windows and macOS install run in T2 only: the one job without a local twin.
`testsFor` keeps no list: build files give modules and source sets, test literals and imports give the tests; it names a path no suite reaches.
[0354](../decisions/0354-the-test-selection-is-derived-from-the-build-and-the-tests.md): `TestsForCoverageTest` fails on a path no suite reaches.
`testsFor` ends with one `read: <file>` line per spec or rule whose path-scoped pointer matches a changed path.
A requirement whose `Governs:` glob matches adds `read: <spec>#<requirement>`, else the capability page `openspec/specs/governs.md` names.
GitLab runs compose alone: kind needs a privileged runner. Absolute stand budgets need `-Pbudgets=true` on the idle reference machine.
CI sets no time ceiling; the ceilings below and `suite-minutes` run locally.
A `schedule` run starts late under GitHub load and runs the default branch's latest commit
([events](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows),
checked 2026-11-19): the old `0 4` cron started 08:20-08:40 late on 2026-11-16..18, so the cron sits off the hour.
Under heavy load GitHub drops a scheduled run (none on 2026-11-23):
`gh workflow run nightly.yml --ref main` starts it on demand. Times are wall clock, dated in `measurements.md`.

## What each suite proves

| suite | proves | needs | time |
|---|---|---|---|
| `test` | units, rules, properties, mutants on the diff | JDK | ~2 min |
| `boardTest` | the board in Chromium: cards, verbs, tabs, reports | Playwright | ~1.5 min |
| `e2eTest` | a task's flow through real git, tmux and a scripted agent | git, tmux | ~2 min |
| `linuxDriverTest` | the Linux terminal and desktop drivers | a Linux display | unknown |
| `guardsTest` | each contributor guard refuses what it names and passes what it must | shellcheck, bats, jq | unknown |
| `standTest -Pmodelfree` | recorded task flows replayed in jagt's container, and the server scenarios (start, login, a task to review, MCP door, `/state` p95) on `-Pengine=host`, `compose` or `kind`; JVM kill, container or pod replacement and an image upgrade on the old volume | docker, kind, kubectl | see `measurements.md` |
| `standTest` | live scenarios with a real agent | tokens | ~10–13 min |
| `:stand:realWorkRun -Pcase=<id> -Ptrack=server\|desktop` | one case of the real-work corpus on its example projects in a throwaway home, its record in `stand/build/realwork/`; its human approves, deploys and answers; ends on `finish` in the home, every task finished or `-Plimit` minutes (40), the record naming which. After a release, in the post-release batch, never in `test` or CI ([0299](../decisions/0299-an-emulated-real-work-run-stands-beside-the-stand.md)) | tokens; docker but with `-Pengine=host` | unknown |
| `:stand:realWorkRun -Pdry` | the same home with a scripted session for the agent: intake opens the case's ticket, and each project's pipeline, retry, deploy and peer commands run once; exits non-zero naming the case and its observed status when its `dry` line is missed ([0390](../decisions/0390-a-release-is-gated-by-the-real-work-run.md)); the stand job on compose runs it as `gateStand -Pdry` | git, tmux, python3 | unknown |
| `standTest -PopencodeEndpoint` (`AdversarialStandTest`) | a light model plays one wrong act into each turn of an honest recording, on `-ProleModel` keyed by the variable `-PopencodeApiKeyEnv` names; every task reaches deploy or a named stop, and a finding prints a `fault-schedules.txt` row. At each minor release and in the refresh's behaviour gate, never in `test` or CI | an endpoint, tokens | unknown |
| `promptEval`, `roleEval` | the brief and the Master judge their cases right | tokens | unknown |
| `roleEval -ProleCases=30,32`; `roleEval -ProleCli=opencode` | only the role's cases whose file number prefix is named (`30-*.yml`), a prefix matching no file failing the task; a role's cases, the Master's but, on `-PopencodeEndpoint` and `-ProleModel`, keyed by the variable `-PopencodeApiKeyEnv` names | as `roleEval`; opencode | unknown |
| `promptEval -PlocalEndpoint` | the rows on `-PlocalModel`, keyed by the variable `-PlocalApiKeyEnv` names | an endpoint | unknown |
| `roleEval -Prole=code-reviewer` | the reviewer's brief finds a case's file and pattern, and no finding on a clean diff; a rating becomes a case: `code-reviewer-lesson` | claude, tokens | unknown |
| `roleEval -Prole=session` | the session brief ends each step's turn with its case's report; `testsFor` names it on a change to the brief or a case | claude, tokens | unknown |
| `docsEval` | the lightest model (`-PdocsModel`), given one typical task per `AGENTS.md` read-first row (`docs/eval/*.yml`, `-PdocsCases=03,07`) in a clone of the working tree, opens the files its case names in 2 of 3 runs; run on a change to the table, a path-scoped rule or a spec's path, and fix the doc a miss names | claude, tokens | unknown |

## A change runs the heavy suites it reaches

Before its commit, a change touching a path below runs that suite too; the session's commit gate reads this table and
adds them itself. 9509dbb2f changed the server starter with `test` alone and broke every login under compose.

| path (extended regex) | suite |
|---|---|
| `^(Dockerfile\|Dockerfile\.dist\|docker-compose\.yml\|entrypoint\.sh\|jagt\.server\.yml\.dist)$` | `standTest -Pmodelfree -Pengine=compose --rerun-tasks` |
| `^kubernetes\.yml\.dist$` | `standTest -Pmodelfree -Pengine=kind --rerun-tasks` |
| `^(orchestrator-backend/docker/\|base/\|orchestrator-backend/scripts/linux-test-deps\.sh$)` | `standTest -Pmodelfree -Pengine=compose --rerun-tasks` |
| `^(board\|orchestrator-backend/src/boardTest)/` | `boardTest --rerun-tasks` |
| `^orchestrator-backend/stand/` | `standTest -Pmodelfree --rerun-tasks` |
| `^fitness\.yml$` | `fitnessRaises` |

## Hot spots

`./gradlew -q hotSpots` names the ten main classes with the most fix commits of 30 days and fails past `hotSpots.max` in `gradle.properties` or
below it; the release review runs it ([0251](../decisions/0251-the-classes-the-fixes-return-to-are-named-at-every-release.md)).

The row `families-per-class` of `fitness.yml` reads the same history through `hotSpotFamilies`: a class fixed in more defect families
than its ceiling fails the build ([0302](../decisions/0302-a-class-fixed-in-many-families-is-a-wide-state-holder-and-splits.md)).

## Context ceilings

- `test`, `boardTest` and `e2eTest` each end in a check summing Spring's cache misses from their test reports (`contexts-test`,
  `contexts-board-test`, `contexts-e2e-test` in `fitness.yml`): past the ceiling the build fails naming the suite and count.
- Ceilings start at the measured count and only go down ([0187](../decisions/0187-a-suite-creates-no-more-spring-contexts-than-its-ceiling.md)).

## Every run's ceiling is soft

Every local run (a suite, a gate, an eval, a script, an agent's command) has a ceiling from its measured time. Past it,
the run finishes and its result counts; the overrun is reported and measured. Only a hang guard at three times the
ceiling stops a run ([0139](../decisions/0139-every-suite-ends-within-one-ceiling.md)).

## The local CI

Each CI job runs one `gate<Job>` task (`gateTest`, `gateHeavy`, `gateStand`, `gateInstall`, `gateRelease`, `gateCodeql`;
the nightly's `gateRepeat`, `gateProperties`, `gateScan`)
and no other Gradle line (`workflow-gradle-lines`); `scripts/ci-local.sh` runs the same line. Both CI engines set
`-Ptimed=false`: no time limit, no time record, no timing gate; a job's timeout is its only stop
([0139](../decisions/0139-every-suite-ends-within-one-ceiling.md)).

| job | local twin |
|---|---|
| `test`, `heavy`, `stand` (compose), `install` (ubuntu) | `ci-local.sh <job>`: in the pinned CI image (`base/Dockerfile.ci`, built locally while its digest is not pullable) with a Docker engine of its own, online, `-Ptimed=false` |
| `install` (macOS) | `ci-local.sh install-macos`: natively, on a Mac |
| `install` (Windows) | none: a Mac cannot run it; the pull request's CI run reproduces it |
| `stand` (kind) | `ci-local.sh stand-kind`: the compose twin's image and engine, kind's tools installed in its run |
| `release` | none: the merge's CI runs `gateRelease` on the tree the request proved |
| CodeQL | `ci-local.sh codeql`: the pinned action's CLI bundle over the same databases, config and suite as `codeql.yml`, ending in its severity-error rule (`codeql-errors.sh`) |

- Only the argument-free run, every job above green, records the tree for the push guard.
- A CI red after a local green is a defect ([testing](testing.md)).

