## ADDED Requirements
### Requirement: A shared stop is refused behind any wrapper
`no-shared-kill.sh` SHALL refuse a Gradle `--stop` or a `pkill` of java or gradle behind `timeout`, `env`, `VAR=`, `gradle-slot`, `nice` or `sh -c`.
#### Scenario: A stop behind a wrapper
- **WHEN** the line is `timeout 60 ./gradlew --stop` or `~/bin/gradle-slot pkill java` **THEN** refused; `~/bin/gradle-slot ./gradlew build` passes
