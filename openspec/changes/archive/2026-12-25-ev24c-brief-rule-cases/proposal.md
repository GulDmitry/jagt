## Why

Eight rule lines of the master and acceptance briefs and cases had no case: nothing could assert a call made or not made,
and the acceptance eval read only the `accept` step.

## What Changes

- A master or acceptance case lists the calls it needs heard and barred in `expect.calls`.
- An acceptance case names its brief step in `step:`, `accept` by default; a case with no `ending` judges none.
- Seven new cases cover eight rule lines; `brief-rule-has-eval-case` falls from 15 to 7.
