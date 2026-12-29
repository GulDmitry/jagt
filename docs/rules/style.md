# Conventions and code quality

[← AGENTS.md](../../AGENTS.md)

## Writing

- **Java follows Google style**; Checkstyle's Google checks gate every source set, Javadoc checks off; `gradle/checkstyle/` holds the config.
- **google-java-format's output is the layout**; a check contradicting it is switched off as the Checkstyle counts rule
  below says ([0143](../decisions/0143-checkstyle-gates-parameter-and-component-counts.md)).
  Write to it: a line ≤ 100 columns, wrapped before a `.` or after `(`, indent 2, continuation 4; no unused import;
  overloads adjacent; no one-letter word in a name (`ofA`).
  Error Prone runs with `-Werror` on every set: `&&` inside `||` takes parentheses.
- **Build versions live in `gradle/libs.versions.toml`**, Java and Node in `.tool-versions`; `inline-dependency-version*` rows fail a literal.
- A comment is deleted on sight: narration of the code, an argument a change is correct, how the code got here, a fact held elsewhere.
- **A diagram answers what no text or generated page answers**, and names no status, class or count a test does not pin.
- **A situation is a scenario in its spec** (`openspec/specs/`): "the request does not target the base branch → …".
- The one exception to English (AGENTS.md) is functional: `KittyTerminalDriver`'s ЙЦУКЕН keymap (`map=cmd+м …`).
- **A form field explains itself with a placeholder**, never a paragraph beside its button; the `*-state`
  spans are progress and verdict slots and start **empty**.
- **The same standard is demanded of the agents**, in the `context` step of `roles/session/brief.md.dist`, its `<how_you_write>`;
  a skill outranks the brief wherever the machine has one. `initialize_task` alone writes that brief, so an
  existing worktree keeps its wording; the relay `ship` names the description rule.
- **Prompt structure** (Anthropic guidance) in every prompt jagt writes: named XML sections (`<role>`,
  `<rules>`, `<output_format>`, `<examples>`), preamble forbidden explicitly, and "respond directly" rather
  than "do not think", which leaks `<thinking>` tags. Evidence: [structured-text](../research/structured-text.md).
- **Never ask a CLI system prompt for JSON by wording alone**: the one place jagt takes JSON from a model is
  the headless assistant, where `--json-schema` constrains decoding.

## Every log line has the same grammar

AGENTS.md: every log line is structured. The file log is ECS JSON:
`log.atWarn().setMessage("read failed").addKeyValue("url", url).addKeyValue("cause", failure).log()`;
`logging.pattern.console` carries `%kvp`.

- **event**: 2 to 4 lowercase words, subject then state, past tense (`read failed`, `mcp probe skipped`,
  `worktree orphaned`, `process launched`), no punctuation, no values.
- **keys**: one word each, lowercase, from the shared vocabulary and never invented twice for one thing — `ref url api task alias project repo path
  file from to branch session window pid cmd exit tool method channel job port attempt limit tokens mcp servers status previous outcome said
  cause effect fix note role key value origin model trigger fingerprint kind peer mode repeats promptChars prefixChars resultChars request step
  worktree reason title jar by turn tasks rule question calls action sha verdict point tookMs replyTo chars hash posted failed`.
- A line naming `task` gets its `alias` from `TaskAliasLogFilter`; write `alias` only for a task the state has not stored yet.
- `ref` is what was being read, `url` an address fetched or served, `said` the sentence a surface showed a
  human. One key means one type everywhere, and a number stays a number (`secrets=102`).
- `cause` is the failure itself, never null or blank (`Causes.of(e)`, stderr, exit line; a throwable also goes in
  `setCause(e)`; `failure-cause-from-message`),
  `effect` what jagt did instead, `fix` exactly one command or setting — never advice.
- **Never** in a value: prose, sentences, em dashes, a trailing period, a capital first word (identifiers keep
  their case), two facts, or anything that explains, reassures or advises.
- **ERROR** jagt could not do it and it must be fixed; a refusal or an expected outcome is never ERROR · **WARN** it degraded, skipped
  or fell back · **INFO** a state change a human wants to see · **DEBUG** internal.
- INFO is for work nobody watched; a verb a human pressed logs nothing — `activity` reads that convention back.
- **Above DEBUG a line stays one line**: text jagt did not write — stderr, a model's words, a command, a list —
  goes through `OneLine.clipped`; the whole of it, when worth keeping, is a DEBUG line of its own.

## Code quality

Each rule below is AGENTS.md "Code" / "First priority"; only its why and details stand here.
**Write it so the checks pass the first time**: the habit per check in [`write-clean.md`](style/write-clean.md).

- **The test is the litmus of the production code**: ~5+ objects of setup or high cognitive load is a smell in the
  **production code**.
- `RingsFitness` fails an inner module naming an outer type; review a caller named as a concept.
- **Duplication** is found by PMD's copy-paste detector: identifiers and literals count, so a copy with other names is still found.
- **Cognitive complexity** is PMD's count of Sonar's metric ([0053](../decisions/0053-a-method-reads-at-cognitive-complexity-twelve-at-most.md)):
  over it, extract a named step. The ceiling only falls: `refresh` lowers it once few methods stand above the next step.
- **Checkstyle counts** ([0143](../decisions/0143-checkstyle-gates-parameter-and-component-counts.md)): over them, nested records or a builder.
  A suppression carries its reason and estimated cost. **A linter check (Checkstyle, Spotless, any rule config) is never
  removed**: one switched off is commented out in its config with its reason beside it.
- **Every linter rule has one verdict** ([0278](../decisions/0278-one-aspect-one-linter-in-a-fixed-order.md)): on, or off with its
  owner or the jagt rule it contradicts, in [`linters.md`](style/linters.md).
- **Static state** ([0160](../decisions/0160-the-chart-is-an-instance-and-start-work-is-an-event.md)): a static method reads only its
  arguments and immutable constants. A class needing a clock, a file root,
  the composition or a registry is an instance built by its `*Wiring`. `@PostConstruct` validates configuration only;
  no field `@Autowired`, no `static {}` initializer, no `ApplicationContext` lookup. Exempt by name: `TaskAliasLogFilter`,
  `AbortedConnectionFilter` (Logback predates the context). A global is a second constructor nobody sees; a hook only
  tests call sidesteps `constructors-called-from-main`. Existing offenders sit in the frozen store
  `src/test/resources/archunit/`, which only shrinks.
- A rule grandfathering old code reads a file-based store or the last release tag's range, never a constant (fitness row `repository-state-literals`).
- Over the ceiling, group by composition and never inheritance, or use a registry of small units
  (`surface/mcp/McpTools`, `Move.actions()`).
- **English and UTC** ([0055](../decisions/0055-jagt-speaks-english-and-keeps-utc.md)):
  `BoardAssetsTest` also fails the browser's locale and zone; fitness row `board-clock`, its clock.
- **Lombok writes every mechanical constructor, wither and builder**: which annotation for which need, and the
  forbidden ones, in [`lombok.md`](style/lombok.md).
- **What may be null is `@Nullable`**, all else not: NullAway fails the build
  ([0034](../decisions/0034-null-is-declared-and-the-compiler-checks-it.md)).
- **Code speaks the Java the build targets**: record and switch patterns, `instanceof` patterns, switch expressions,
  a single expression where a stream or `Optional` says it; a toolchain bump applies its new forms tree-wide.
  Error Prone fails the build on a missed `instanceof` or switch form in every source set
  ([0165](../decisions/0165-error-prone-keeps-the-java-the-build-targets.md)).
- On every code + test change the production code is refactored until its tests are light.

## Code review is mandatory after every code change, before committing

AGENTS.md: code review before every commit. State the scope and a **level** every time. Stay at `medium` unless the
change is genuinely subtle — above it, eight to ten finder subagents plus a verifier each re-read the changed
files. Re-review if the fixes are non-trivial.

Before a release, or after work spanning many commits: the `release-review` skill, judged against what is decided
([0032](../decisions/0032-a-global-review-is-judged-against-what-is-decided.md)).
