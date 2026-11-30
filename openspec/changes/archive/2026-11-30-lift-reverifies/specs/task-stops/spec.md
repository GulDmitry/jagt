## MODIFIED Requirements

### Requirement: A repeated failure lifts on the next tier
#### Scenario: A lift verifies the same tree again
- **WHEN** ABC-42 stops on UNCHANGED_FAILURE, you fix what failed outside its tree (a stale cache), and press `lift`
- **THEN** its next hand-back of the same tree is verified again, never stopped on the earlier failure
