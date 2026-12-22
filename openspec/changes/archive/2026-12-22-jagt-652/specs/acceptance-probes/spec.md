## ADDED Requirements

### Requirement: A build tool's own crash is no verdict on the code
A verify command or probe failing on the build tool's own exception, no test failed, SHALL run once more and not be relayed.
A second such failure SHALL list the check unverified, naming the tool error; the task goes to the human, never stopped as `UNCHANGED_FAILURE`.

#### Scenario: A build tool crashes on its own files
- **WHEN** a probe exits 1 on `java.nio.file.NoSuchFileException` under `build/test-results` and no test failed
- **THEN** it runs once more and nothing is relayed
- **WHEN** the second run fails the same way
- **THEN** the check is listed unverified, naming the exception, and the task is not stopped
- **WHEN** the output names a failed test as well **THEN** it is relayed as the tree's failure
