## MODIFIED Requirements

### Requirement: Layers point one way
A project SHALL keep every dependency pointing inward and every package on the map of its kind, each held by a rule test.
No package or class SHALL see one that sees it back; a parent may see its children.
#### Scenario: An inner ring imports an outer one
- **WHEN** a class imports from a ring outside its own **THEN** `rings` fails naming it; board JS: `import-x/no-cycle`, five imports a module
#### Scenario: A package is on no kind
- **WHEN** a package sits on no kind or holds three of a kind with no sub-package **THEN** `PackagesTest` fails; `KindsTest` holds each kind's one job
#### Scenario: An import closes a cycle
- **WHEN** an import, a static constant import included, closes or swaps a cycle **THEN** `package-cycles` or `class-cycles` fails naming it
