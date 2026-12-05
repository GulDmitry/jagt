# 0278 — One aspect, one linter, in a fixed order

[← decisions](README.md) · rule: [`ARCHITECTURE.md`](../../ARCHITECTURE.md#the-kinds) · on:
[0180](0180-each-spheres-industry-standard-is-jagts-floor.md), [0143](0143-checkstyle-gates-parameter-and-component-counts.md),
[0162](0162-a-check-holds-for-all-code.md)

## Status

Decided 2026-12-05 by the owner; accepted with the commit landing the inventory and every link's gate.

## Context

- Each linter jagt runs ships far more rules than jagt turned on: PMD ran one rule, Checkstyle the Google checks and two counts.
- PMD 7.29.0's full catalog found 34,008 findings on main code, 3,522 once the rules contradicting jagt are off.
- Two tools checking one aspect report one defect twice and drift apart in their thresholds.

## Decision

- Every aspect any of jagt's linters can check is checked, by exactly one of them.
- The owner of an aspect is the first in this chain that checks it:
  1. jagt's own rules (AGENTS.md, `docs/rules/`, the `fitness.yml` rows checking what no tool does).
  2. The compiler, type-resolved and failing at compile time: every javac `-Xlint` warning, every Error Prone check
     the tool enables by default, NullAway.
  3. PMD: every rule of every Java category.
  4. Checkstyle: every module.
- Each link turns on everything it can check, at the tool's default properties, unless an earlier link overrides it:
  owns its aspect, or holds a jagt rule it contradicts (google-java-format's layout keeps Checkstyle's Google values).
- A `fitness.yml` row checking what a tool's rule checks is removed for that rule (`broad-catches` for PMD's
  `AvoidCatchingGenericException`).
- One inventory names every rule of every link with its verdict: on, off with the link owning its aspect, or off with
  the jagt rule it contradicts.
- Every link gates every source set at zero findings; a finding is fixed before its rule lands.

## Rejected

- PMD before the compiler: it reads raw source without types or Lombok's expansion, so the weaker check would win.
- SonarQube as a link: it analyses only against a server, and jagt runs none.

## Reopen when

- A tool joins or leaves the chain, or a link starts checking an aspect a later link owns.
