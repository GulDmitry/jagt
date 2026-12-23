## Why

A ticket with an empty body or no change to build started a session that guessed a subject: no rule made the missing subject a question.

## What Changes

- A ticket naming no change to build is one question; the session edits and pushes nothing before the answer.
- The session brief's rule 1 says so; two `roleEval` cases pin it.

## Capabilities

### Modified Capabilities

- `attention`: a ticket with no subject is a question.
