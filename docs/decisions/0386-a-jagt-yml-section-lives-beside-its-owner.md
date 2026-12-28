# 0386 — A jagt.yml section lives beside its owner

[← decisions](README.md) · rule: [`components`](../rules/components.md) · spec: [`startup`](../../openspec/specs/startup/spec.md) ·
extends [0222](0222-jagt-yml-schema-is-generated-from-the-config-records.md),
[0357](0357-the-config-records-are-the-schema-and-an-unknown-key-refuses-the-start.md) ·
on [0285](0285-a-guarantee-has-one-gate.md), [0162](0162-a-check-holds-for-all-code.md)

## Status

Accepted 2026-12-28 by the owner's standing order on architectural findings, for register row P24, with its first landed records.

## Context

- `ConfigFile` held 21 nested records, one per `jagt.yml` section, and every fix adding a key edited it.
- It topped the defect-share hotspots, though the fixes belonged to unrelated readers.
- 0222 and 0357 make the records the schema: `ConfigSchema` reads `ConfigFile` and each record by components, wherever the record lives.

## Decision

- **A section's record is a top-level record in the package that reads it**; `ConfigFile` composes them and holds a component of that type.
- **`ConfigFile` gets no new nested record**: the row `config-file-records` counts them, and the count only falls, to 0.
- **Placed by domain, below `service`**: `notify`, `job` and the adapters read `service`,
  so a record in the reader's own package makes a package cycle (0307).
  Each record sits in the lowest package `ConfigFile` may import:
  `config/session` (`AgentConfig`, `RoleConfig`, `WorktreeConfig`, `AutoplanConfig`, `VisualizeConfig`, `DiagnoseConfig`, `SessionsConfig`),
  `config/review` (`CodeReviewConfig`, `AutoReviewConfig`, `ArbiterConfig`, `DeployConfig`, `ReviewingConfig`),
  `config/outside` (`TrackerConfig`, `NotificationsConfig`, `JobsConfig`, `CustomJobConfig`, `OutsideConfig`).
  `config/declared` keeps `LoopBreakerConfig`, `ViewerConfig`, `SandboxConfig`: their readers span layers.
- `SessionsConfig`, `ReviewingConfig` and `OutsideConfig` are the `@JsonUnwrapped` groups that keep `ConfigFile` under the component limit.
- A record with a nested inner record moves with it. A package at its class ceiling takes a new package, never a raised number.
- A wither no code calls is deleted, never re-seated in the ArchUnit store: the store only loses lines.
- The schema output is unchanged; `ConfigFile` holds no nested record and the row stands at 0.

## Rejected

- A new `@ConfigurationProperties` record per section now: it changes when a key is read (once, not per access) and breaks the re-read keys.
- One big move at once: each record has its own readers; one reviewed step each keeps the schema test the proof.

## Reopen when

- A section's record needs a type of a module `config/declared` may not import.
