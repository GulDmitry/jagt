# 0320 — UX is a sphere, its floor Nielsen's ten heuristics and WCAG 2.2 AA

[← decisions](README.md) · rule: [`ux`](../rules/design/ux.md) · on [0180](0180-each-spheres-industry-standard-is-jagts-floor.md)

## Status

Accepted 2026-12-23 with the commit landing `docs/rules/design/ux.md`, by the owner's order of 2026-12-11:
the board gets an architecture as the code has one.

## Context

- 0180 lists the spheres whose industry standard is the floor; the interface is none, so a friendlier screen was judged by taste
  and each screen question went to the owner.
- The board's rules lived in AGENTS.md "Interfaces" and `design.md`: what a mark costs and what a colour means, not how a human
  completes a journey.

## Decision

- **UX is a sphere of 0180**: its standard is Nielsen's ten usability heuristics and WCAG 2.2 AA.
- **`docs/rules/design/ux.md` is the board's UX architecture**: its journeys and principles decide a screen question;
  a finding names its heuristic and the principle it breaks.
- **A verb behind the overflow stays in sight**: it is listed with its key, and the palette still reaches it.
  This amends the owner's order of 2026-11-30 where that order made a verb leave the card.
- **The `ux-review` skill scores the board**: Nielsen's severity per finding, a score per journey.
- **A task whose Kind names UX** is accepted by the backlog's `review-check.sh`, as for any other sphere.

## Rejected

- A UX rule per screen change: each answer goes to the owner again, and the board drifts between answers.
- A written palette and mark list alone: they decide a colour, never a journey.

## Reopen when

- Nielsen's heuristics or WCAG publish a version jagt's sphere has to follow.
