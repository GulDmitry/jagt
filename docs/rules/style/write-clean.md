# Write code the checks pass the first time

[← style](../style.md)

Each habit keeps one check green. The limits live in the check configs, never here:
[`ruleset.xml`](../../../orchestrator-backend/gradle/pmd/ruleset.xml) (PMD's default where it sets none),
[`checkstyle.xml`](../../../orchestrator-backend/gradle/checkstyle/checkstyle.xml) and [`fitness.yml`](../../../fitness.yml).

| when you write | do this | the check it keeps green |
|----------------|---------|--------------------------|
| a method | one job; a second loop, a nested `if` or a second step becomes its own small method; return early | `CyclomaticComplexity`, `NPathComplexity`, `cognitive-complexity` |
| a class | one responsibility; a method serving another reason goes in a new class before the limit, not after a red | `TooManyMethods`, `GodClass`, `CouplingBetweenObjects`, `ExcessiveImports` |
| a constructor | its collaborators grouped into a component past the target | `collaborators-per-class`, `ParameterNumber` |
| a record | `defaults()` and `withX` withers or a builder, never a long component list | `RecordComponentNumber` |
| a literal in a condition | a named constant | `AvoidLiteralsInIfCondition` |
| a string comparison | the literal first: `"x".equals(value)` | `LiteralsFirstInComparisons` |
| a lambda that only calls one method | a method reference | `LambdaCanBeMethodReference` |
| the same block twice | one holder, a builder or a parameterized test case | `duplication` |
| a test class | one class per business case; a growing one splits by case | `TooManyMethods` (tests count) |
| a long line | a break at an argument or an operator | `LineLength` |

Before the commit, run `pmd<SourceSet>` and `checkstyle<SourceSet>` of every source set you changed.
