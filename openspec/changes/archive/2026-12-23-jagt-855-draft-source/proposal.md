## Why

A ledger `Drafted` entry is written only by the bot-answer path, which runs on requests no task holds. The ship hold on an owed draft therefore reads only a request that held a draft before a task took it. The spec named "a draft" without its source.

## What Changes

- The ship hold's requirement and scenario name the source: a draft in the request's ledger, written by a bot answer.
- The session's reply drafts keep their own gate in the review spec; no second writer of `Drafted` is added (decision 0285).

See decision 0311.
