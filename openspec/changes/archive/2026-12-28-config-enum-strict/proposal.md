## Why

An empty `auth.mode` bound as unset and ran its default: a binder reads a blank enum as no value, so any enum-typed key written empty runs its default in silence.

## What Changes

- `ConfigSchema.badValues` walks `jagt.yml` as written and names each value of an enum-typed key that is empty, null or names no constant.
- `ConfigCheck` refuses the start on each, naming the key and the constants; it also names them when the file does not bind.
- The coded fitness function `config-enum-strict` (`ConfigEnumStrictFitness`) counts every enum-typed key of `ConfigFile` and of each `@ConfigurationProperties` record that the check does not refuse written empty.
