## ADDED Requirements

### Requirement: A brief a human edited is flagged as not covered by the evals
Each read of the board's state SHALL compare every `roles/<id>/brief.md` with its shipped `brief.md.dist`; a brief with no shipped copy is not compared.
Where one differs, the head SHALL carry one `NOTE` chip, `brief-edited`, its hover naming each differing file and saying no shipped eval covers it.
The chip replaces nothing: no card stops and no job refuses. It ends on the read that finds the files equal.
#### Scenario: An edited brief is flagged
- **WHEN** `roles/master/brief.md` differs from `roles/master/brief.md.dist`
- **THEN** the head shows one plain chip `brief edited, no evals`, its hover naming `roles/master/brief.md`
- **AND** no card stops and no job refuses
#### Scenario: A brief equal to the shipped one
- **WHEN** the human sets `roles/master/brief.md` equal to its shipped copy, or deletes it
- **THEN** the next read shows no such chip
