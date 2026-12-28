# 0291 — Every fact the chart reads is a typed observation

[← decisions](README.md) · rule: [`principles`](../../openspec/specs/principles/spec.md) · on [0285](0285-a-guarantee-has-one-gate.md)

## Status

Accepted 2026-12-22. Supersedes in part [0103](0103-a-round-is-the-same-by-its-facts-not-its-brief.md): a round's key is the host's ids,
never the brief or the model's failure line. Amends [0080](0080-a-repeating-round-ends-in-one-stop.md): a round repeats by its key;
[0073](0073-cases-are-the-humans-and-the-stand-comes-first.md): a reply no case takes is refused in the turn, not stopped.

## Context

- Of ~413 product fixes since 2026-10-01 (a heuristic sort), 19 were inside the chart, none since 12-10; 136 read a fact
  wrong from outside, 23 of the 52 since 12-10. The model checker proves the chart's input, never its reads.
- Round identity, ~60 fixes: `RoundVerdicts` keys a red round on the model's first failure line; an unknown id digests the brief.
- Repository change, ~48: `WorktreeChanges` answers an unreadable repository as work, as clean, or by a throw, per method.
- Reply legality, ~55, the top stop class: `ReplyDoor` checks a reply after it is sent; the tool offers every reportable status.
- Since 11-26, 88 of 145 `Case:` fixes were spec gaps: no requirement says what a round, a change or a legal reply is.

## Decision

- **A fact the chart reads is an observation**: a typed record of ids, enums, numbers and booleans, naming its coverage:
  what the read saw (repositories, request, threads, commit, jobs) against what the source holds.
- **Every observation has an unread variant with its cause**; no caller maps it to true, false, empty or a default.
- **Outside text never becomes a fact unparsed**: model, CLI-screen, git and code-host text is parsed once, by its
  source's reader (the code-host driver, the git reader, the protocol parser); nothing downstream parses again.
- **A model's answer is a judgement, never an observation** ([0006](0006-the-machine-owns-every-move-a-model-only-judges.md)).
- **Unsure of its coverage, an observation is read again**, bounded by its `StepPolicy` row (0260), never a fallback key.
- **Hard check**: row `observations-typed` (`ObservationsFitness`) counts a `String`, `Optional<String>`, `List<String>` or
  `JsonNode` component of a `TaskMove.Observed` record or an `Observation`; an `Observation` with no unread variant; an
  `Observation` built in a class depending on `port/assistant`. A ratchet at 5, falling to 0.
- **First applications** (JAGT-802), each with its pin: `RoundKey` from host ids alone, loop counts derived from the round
  log (`round-key-reader`); one `RepoChange` per repository with `Unreadable` (`repo-change-reader`); the allowed replies
  from the chart and the cases in the report tool's schema, refused in the turn (`reply-set-owner`).
- Three refused replies in one turn owe the MISS stop through `OwedStops`; `ShipService` refuses an unreadable repository.
- A round's head commit is the host driver's read, not git's `origin/<branch>`; a command-driver host keys a round on
  its threads, its coverage naming head and jobs unread. `ports` is 60: `HostPipelines` splits the pipeline role off `CodeHost`.
- The refusal in the turn is the one gate, the narrowed tool schema a hint. Next application: `WorktreeChanges.state()`.

## Rejected

- A fix per read where it broke: 136 fixes, and the layer is still the largest.
- A model judging whether two rounds are one: a loop guard must hold when the model is the loop (0061).
- A typed list over today's strings: it types the container, never the fact.
- A gate per caller beside the reader: two homes for one guarantee (0285).

## Reopen when

- A fix of round identity, repository change or reply legality lands after its step is done.
- A step stays unread past its `StepPolicy` budget more than rarely: its source cannot name its coverage.
