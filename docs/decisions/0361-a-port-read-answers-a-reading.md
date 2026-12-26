# 0361 — A port read answers a Reading

[← decisions](README.md) · spec: [`principles`](../../openspec/specs/principles/spec.md) · on
[0291](0291-every-fact-the-chart-reads-is-a-typed-observation.md), [0285](0285-a-guarantee-has-one-gate.md)

## Status

Proposed 2026-12-25 for register row P15, awaiting the owner's acceptance.

## Context

- 8 of the fixes mapped to register row P15 read an outside source wrong: a credential refusal read by a number, a git transport
  failure, a usage window, a refused read counted as failure, a transcript entry type.
- A port answering `Optional`, `boolean` or a collection has one value for "nothing there" and "could not look":
  `humanExchangeOpen` answered false for a session record that failed to read.
- 0291 types the facts the chart reads; the ports that fetch them kept their untyped answers.

## Decision

- **A port read answers a `Reading`** (`task/observe`): `Read` the fact, `Unreadable` with its `Observation.Cause`, `Refused` naming
  the seam whose credential the source rejected, `Gone` where the source holds nothing.
- **Hard check**: row `port-reads-typed` (`PortReadsFitness`) counts every method of a `port..` interface answering an `Optional`,
  a boolean, a collection or an `Answer`, but the interfaces and methods the class lists as no outside read (a capability, a rule, an
  in-process store, a write, a model's judgement). A ratchet at 36, falling to 0: the code host, tracker and assistant ports answer
  `Answer` today, not yet a `Reading`; `SubscriptionUsage.Answer` is already a typed three-way answer ([`seams`](../rules/seams.md)).
- **One seam per step**: `AgentTranscript.humanExchangeOpen` is the first (unreadable record, no record, open, closed).
- **The fake contract is P12's**: a `Fake*` answering `Unreadable` to a transport failure waits on its port's contract test,
  `fakes-have-contract`.

## Rejected

- One commit retyping every port: 20 reads over 14 ports, each with its own callers and tests.
- A `Reading` inside `port/`: `ports` counts interfaces, and the type is a fact of the chart, as `Observation` is.
- An annotation naming a method an outside read: a second list to keep; the exemption list sits beside its check.

## Reopen when

- A fix of an outside read lands in a seam the ratchet already counts as typed.
- A port method outside the exemption list answers an outside read no `Reading` can carry.
