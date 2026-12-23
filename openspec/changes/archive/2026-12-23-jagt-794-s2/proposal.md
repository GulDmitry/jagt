## Why

A Master review quotes every role the whole diff, though a role reads only the paths its `applies` globs name; the quote is the largest part of each call's cached prefix.

## What Changes

- A role with `applies` globs is quoted only the file diffs under them; a role whose globs match no file diff is quoted no diff, and says so.
- The `assistant call tokens` line carries `prefixChars` and `resultChars`, so a round's cost is read without transcripts.
- The master spec's role and charge requirements are compressed to stay under the page budget.
