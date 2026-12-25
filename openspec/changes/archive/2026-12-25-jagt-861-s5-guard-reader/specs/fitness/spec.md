## MODIFIED Requirements
### Requirement: A coded fitness function is a Fitness class found by id
A fitness function only jagt's domain can say SHALL be a Java class implementing `Fitness`, found by id through `ServiceLoader`.
The config holds no script. A `Fitness` class sits in the package `<dimension>.<characteristic>.<subcharacteristic>` of its section.
Its row MAY carry `except`, the names of the files the class leaves out, which the class reads.
#### Scenario: A fitness function found by id
- **WHEN** a fitness function names `fitness: RingsFitness` and a provider carries that id
- **THEN** the class runs and its items fill the report
#### Scenario: A coded fitness function leaves a file out
- **WHEN** a `Fitness` row holds `except: "Invocation"` **THEN** loading keeps it and the class gets it as a selector
#### Scenario: A class in the wrong package
- **WHEN** a `Fitness` class sits in a package other than its section's
- **THEN** the structure check fails naming the class and the section
