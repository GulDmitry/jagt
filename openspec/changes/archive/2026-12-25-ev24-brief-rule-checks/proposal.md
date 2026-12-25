## Why

An eval case compares only a status and an outcome, so a rule line that code enforces (a read's tool limits, a table grammar,
a stop answer's verb) has no case to name. Rewording those lines would drop the rule; a unit test already pins the code.

## What Changes

- A row of `src/test/resources/brief-rule-checks.yml` names a rule fragment of a role and the unit test pinning the code that enforces it.
- `brief-rule-has-eval-case` counts a rule line named by neither a case's `covers:` nor such a row, a row naming no test method, and a fragment naming no rule line.
- New unit tests prove a read refuses an edit, a write, a build, a commit, a push, a press and a click.
- The ratchet falls from 24 to 15.
- A session case may judge the report's message: patterns it must hold, patterns it must omit, a word ceiling (`ReportExpectation`); status and outcome left out are not judged.
- Three session cases cover the report-message line, the failing-tool line and the never-restate line; the ratchet ends at 15.
