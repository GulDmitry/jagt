## ADDED Requirements

### Requirement: A test outside the stand group starts no stand run
A test of any source set but `stand` SHALL NOT call an entry that starts a stand run or runs docker or kind for real.
A mutant of the code under test can turn a refused call into a real one.

#### Scenario: A test names a stand entry
- **WHEN** a test file outside `src/stand` calls a stand entry the row names, such as `StandLauncher.standard`
- **THEN** `tests-never-start-a-stand-run` fails naming the file
