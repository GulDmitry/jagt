# CI divergences

[← ci](rules/ci.md#the-divergence-rule) · [testing](rules/testing.md)

A CI red on a tree the local gate recorded green is a defect in the local run. Each gets one row the day it happens.
`./gradlew divergenceRegister` (from `orchestrator-backend`, needs `gh`) names each red run of a recorded-green tree without a row and fails.

| date | run | tree | class | fix |
|------|-----|------|-------|-----|
| 2026-12-28 | 52265780506 | 4dca0a596 | skipped suites: the JAGT-908 agents ran `testsFor` on their files and neither `boardTest` nor `guardsTest`, so seven board cases that assumed the old Master defaults (`mode` act, `mine` unset) first ran on CI; the board root's `jagt.yml` now writes both, and the cases whose scenario `4884b192db` changed (a failed check or a deploy conflict is the session's turn in `act`, one more stop frame) hold the new one | `BoardRootModel` writes `roles.master`; `testsFor` names every board suite when `flow/` or a `board/` asset changes (`ext.testsForCrossing` of `boardTest`) |
| 2026-12-28 | 52265780506 | 4dca0a596 | load: the repeat-edit guard case asserted 300 ms with the JVM start inside it; a loaded CI runner starts slower, the local run took 125 ms | the case holds a 2 s hang guard, under a full scan's 4 s (spec `guards`) |
| 2026-12-28 | 52252034221 | ddd11ff29 | gate order: `containerUp` runs last in `gateHeavy`, and every heavy run since 48eedf5f6 (a start refuses a `claude` not on PATH, whichever `agent.cli` runs the tasks) stopped earlier on `boardTest`, so the container suite's stub image, which holds no `claude`, first started on this run | the compose test file sets `ORCHESTRATOR_CLAUDE_COMMAND` to the stub script |
| 2026-12-28 | 52215561115 | bb21bdeb0 | font: boardTest is in no local batch line, and a task's targeted boardTest runs on macOS, whose `system-ui` sets narrower than the CI image's DejaVu Sans; `cardsNeverGrowTaller` and `rowBadgeEndsInEllipsisBeforeRowTitleDoes` were tuned to macOS metrics with no slack (a wrapped detail, a title 0px from clipping) and first ran on Linux here | the tool row's ⋯ overflow takes the tool sizing; the row case and the style book's broken card hold text that fits in either font; the class closes once the batch runs boardTest in the CI image (`scripts/linux-suite.sh boardTest`), open |
| 2026-11-26 | 45750010433 | df7be30d8 | load, cause unproven: the Master stall flow's `awaitRun("master-answer")` (the 5 min `WAIT_CEILING`) timed out in e2eTest on a 4-CPU runner shared with boardTest; the log kept only the exception, the artifacts expired, and no local run reproduced it | the awaits name their job and phase, so the next red says which one stood |
| 2026-11-26 | 45763481027 | d7aecc588 | timing: boardTest's context let `TicketPrefetchJob`'s 5 s tick reach the `claude` CLI on a card with a ticket URL; the local run ended the test inside one tick | `BoardPageContext` stubs `TicketTexts` |
| 2026-11-26 | 45750010424 | df7be30d8 | no twin: CodeQL has no local run, and its java/redos found a nested quantifier in `SpecSymbols`'s regex | JAGT-326 |
| 2026-11-24 | 45407359631 | unknown | cache: the nightly's dependency cache lacked Spotless's detached google-java-format, and the local twin ran offline on a cache it had filled with a narrower resolve; a runner has its network | 0238 |
| 2026-11-24 | 45407359631 | unknown | cache: npm answered ENOTCACHED for the board audit from a cache the twin never filled; a runner reads the registry | 0238 |
| 2026-11-24 | 45338587686 | 82aac1dd5 | network: Maven Central kept answering 429 to the hosted runner past every retry; local resolves from its warm cache | 0235 |
| 2026-11-24 | 45322490446 | 4bf02ab22 | network: the CI image lacked zstd, so the test job missed every cached Gradle home and hit Maven Central's 429; local resolves from its warm cache | 1427c09e6 |
| 2026-11-24 | 45309806524 | c675335ec | state: the local engine volume kept the PowerShell image across runs; a runner's engine starts empty and the stand runs offline | c3b4744e9 |
| 2026-11-24 | 45309806524 | c675335ec | user: the runner's uid 1001 has no account in the image, so the session bus failed; locally uid 1000 had one | c3b4744e9 |
| 2026-11-24 | 45309806524 | c675335ec | host: actions/cache hashed the workspace again after the root container's run and failed; no local twin of the cache step | c3b4744e9 |
| 2026-11-24 | 45300396681 | 1f93d8e26 | user: CI's test container runs as root, home /root, whose -root spelling the home-paths scan matched; local ran as uid 1000 | 6f44c43db |
| 2026-11-24 | 45300396681 | 1f93d8e26 | host: a runner's bind mount keeps uid 1001, the job ran as 1000; Docker on a Mac maps owners, so local never saw it | 14680617d |
| 2026-11-23 | 45257927292 | 337cf73dd | no twin: the local audit scanned the SBOM, never the base images base-images.yml scans | 05136a0aa |
| 2026-11-23 | 45209331215 | 7d6ca72b8 | port race: freePort() probed then released a port compose bound later; local ran fewer stand runs at once | cda678495 |
