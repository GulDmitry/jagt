## MODIFIED Requirements
### Requirement: A read runs one parsed command the table names
A read's shell line SHALL be parsed once (`protocol/CommandLine`) and run only as one simple command: an unquoted redirect, substitution,
expansion, newline or open quote, and a line joining commands, SHALL be refused. `port/assistant/ReadVerbs` SHALL be the one table of
program, subcommand and options; a word no row names SHALL be refused.
`git -C <dir>` SHALL check the directory as a path and the next word against the table.
#### Scenario: A shape no row names
- **WHEN** a read runs `git log > f`, `git log; ls`, `git -C <dir> push`, `git -c x=y log` or `./gradlew test`
- **THEN** jagt's read gate refuses it, whichever driver runs the read
#### Scenario: A quoted operator
- **WHEN** a read runs `git log --no-ext-diff --no-textconv --grep='a; b'`
- **THEN** it is allowed: the quoted text is one word
#### Scenario: Combined short flags
- **WHEN** a read runs `grep -rn needle src` or `ls -la`, each flag in the row **THEN** it is allowed, each flag checked alone
- **WHEN** a read runs `grep -rP needle src`, one flag in no row **THEN** it is refused

## ADDED Requirements
### Requirement: A driver keeps no read row of its own
A driver SHALL pass the table's programs as its CLI's coarse allow and keep no row of its own (`fence-single-table`).
#### Scenario: A driver builds its allow list
- **WHEN** a driver builds the coarse allow of its CLI **THEN** it holds the programs of `ReadVerbs` and no row beside them
