# readiness Specification

## Purpose
Holds the probes a container platform asks before sending traffic; read it before changing readiness or liveness.

## Requirements

### Requirement: The readiness probe holds traffic until the start is done
`/actuator/health/readiness` SHALL answer 503 until the start's checks passed and while a project clone runs, 200 otherwise.
It SHALL be a public path of `contracts/openapi.yaml`, answered with no login and from a non-loopback address.
A clone that failed SHALL NOT hold it unready; the board's head shows it.

#### Scenario: The start's checks are not done
- **WHEN** the checks of the start have not finished
- **THEN** the readiness path answers 503

#### Scenario: A clone is running
- **WHEN** a project's clone runs
- **THEN** the readiness path answers 503

#### Scenario: Started and cloned
- **WHEN** the checks passed and no clone runs, and nobody is logged in
- **THEN** the readiness path answers 200

### Requirement: The liveness probe reads only jagt's own state
`/actuator/health/liveness` SHALL answer 200 while the application's own state is correct and 503 once it is broken.
It SHALL be a public path of `contracts/openapi.yaml`, answered with no login and from a non-loopback address.
It SHALL NOT depend on a project clone, the start's checks or any system outside jagt.

#### Scenario: A clone is running
- **WHEN** a project's clone runs and nobody is logged in
- **THEN** the liveness path answers 200
