# 0357 — The config records are the schema, and an unknown key refuses the start

[← decisions](README.md) · rule: [`components`](../rules/components.md) · spec: [`startup`](../../openspec/specs/startup/spec.md) ·
on [0285](0285-a-guarantee-has-one-gate.md), [0180](0180-each-spheres-industry-standard-is-jagts-floor.md), [0162](0162-a-check-holds-for-all-code.md)

## Status

Proposed 2026-12-25 for register row P5, awaiting the owner's acceptance.

## Context

- `jagt.yml` is read by `ConfigFile` (Jackson, re-read per access), by `@ConfigurationProperties` records (Spring, once) and by hand
  (`@Value`, `@ConditionalOnProperty`, the environment). Each reader knew its own keys; a misspelt one ran the default.
- Commit 64dabd8ec made the start note a key no record reads. A note is not a gate, and a key below a bound record was not checked.
- The register counts 10 fixes of this class. Each diff read:

| fix | fault | what catches it now |
|-----|-------|---------------------|
| 64dabd8 | an unread key only noted | `ConfigSchema`: it refuses, and reaches below a bound record |
| eb53b7f | a retired nested key not walked | already `LocalConfigCheck`; now named once beside the schema |
| 6a72182 | a new top-level key beside the per-project one | a misspelling of it is refused; the key's meaning stays its reader's |
| 97a6dc9, 369cfdd, ecae54b | a value or a seam's server name judged wrongly | none: a value, not a key; the existing value checks stay |
| ceecca0 | a data folder default | none: a default, not a key |
| a3eff8e, 8e101a5, 983e9e8 | a bean lookup, a bean parameter, an auto-configuration order | none here: wiring, held by `BeanParametersTest` and the context tests |

## Decision

- **The record set is the schema**: `ConfigSchema` reads `ConfigFile` and each `@ConfigurationProperties` record at its prefix into one
  `KeyShape` tree, by record components. A key only the environment reads (`@ConditionalOnProperty`, a placeholder, a `@Value`) is declared
  on a record too; its default stays at the reader, the record holds the name and the type. A class reads a key through its record by
  constructor injection; only a read before any record exists names it, and `ConfigReferenceTest` fails a spelling no component binds.
- **An unknown key under `orchestrator` is a start problem**, naming the key, the file and the nearest known key
  (edit distance within a third of its length). A retired key keeps its own reason and is not named twice;
  a renamed key still notes until its drop release.
- **No list of hand-read keys exists**: `ConfigReferenceTest` fails a top-level key of the generated schema the start check does not know.
- **`LocalConfigCheck` asks the same `ConfigSchema`**, built from the records on the class path (`ConfigSchemas.ofClasspath`).
- **The start check is the one gate** (0285): Spring's `ignoreUnknownFields = false` is not added beside it.

## Rejected

- Spring's `ignoreUnknownFields = false`: it binds per prefix at context refresh and fails one bean at a time, so the start does not report every
  problem at once; it never sees `ConfigFile` (Jackson) nor a hand read, and names no nearest key.
- `spring-boot-configuration-processor` metadata: it lists bound records only, not `ConfigFile`, and omits a map's value keys.
- A string-distance library for the nearest key: commons-text is on the `pitest` class path only, and its `LevenshteinDistance` counts a swap of
  two letters as two edits, so `mdoe` would miss `mode`.
- Kebab-case spellings below a bound record: `jagt.yml` is camelCase, `docs/configuration/` names each key so.

## Reopen when

- A reader is added that takes a key neither `ConfigFile` nor a record names, or a key only the environment reads needs a nested check.
