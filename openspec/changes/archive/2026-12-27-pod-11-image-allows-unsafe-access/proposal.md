## Why

The image's JVM warns at every start that `sun.misc.Unsafe::objectFieldOffset` is called by `truffle-api`, which GraalJS pulls in. No released version ends it; the tests already pass `--sun-misc-unsafe-memory-access=allow`.

## What Changes

- The Dockerfile's `JAGT_JAVA_OPTIONS` carries `--sun-misc-unsafe-memory-access=allow`.
- Requirement `The image sizes jagt's JVM for a shared pod` of `server-environment`, the JVM options row of `docs/server.md` and decision 0179 name it.
