## MODIFIED Requirements

### Requirement: A refused read is no failure
A Master read SHALL report `failure` only for a fact it could not read at all.
A read the fence refuses, or one another read replaced, SHALL NOT be a failure; `review_replies.md` is fenced.
A review run SHALL allow read-only shell reads in the task's worktree, never their writing forms.
A git read verb behind `git -C <dir>` SHALL be allowed as the bare one is; a writing verb or a config there SHALL be refused.
A shell output redirect into a file SHALL be refused.
#### Scenario: Another read gave the same fact
- **WHEN** the Master's read of ABC-42's `plan.md` is refused and another read gives the same fact
- **THEN** its decision stands and `failure` is blank
#### Scenario: The answer meets the fenced file
- **WHEN** the Master answers a question and `review_replies.md` is fenced
- **THEN** it decides from the code and the question
#### Scenario: A read-only command
- **WHEN** a Master review runs `grep` or `git ls-tree` in the task's worktree
- **THEN** it is allowed; `find -exec` and `rg --pre` are refused
#### Scenario: A writing verb behind git -C
- **WHEN** a review runs `git -C <dir> push`, `commit`, `reset`, `merge`, `add`, `branch -D`, `tag` or `rebase`
- **THEN** it is refused
#### Scenario: A config behind git -C
- **WHEN** a review runs `git -C <dir> -c diff.external=x diff`
- **THEN** it is refused
#### Scenario: A redirect into a file
- **WHEN** a review redirects a read's output into a file
- **THEN** it is refused
#### Scenario: A read behind git -C
- **WHEN** a review runs `git -C <dir> log` or `git -C <dir> diff`
- **THEN** it is allowed
