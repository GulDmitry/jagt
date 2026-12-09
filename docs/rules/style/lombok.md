# Lombok: what to write, what never

[← style](../style.md) · decision [0107](../../decisions/0107-one-lombok-set-core-included.md)

**Lombok writes every mechanical constructor, wither and builder.** A hand-written one Lombok could generate is a
defect. The set holds tree-wide, `core/` and tests included. `orchestrator-backend/lombok.config` fails the build on
every other annotation (`flagUsage = error`).

## Use

| you need | write |
|----------|-------|
| a constructor that only assigns the `final` fields | `@RequiredArgsConstructor` on the class |
| a logger, outside `core/` | `@Slf4j` |
| a copy of a record with one component changed | `@With` on the record |
| a record built from many components | `@Builder(toBuilder = true)` on the record |
| a copy of a record with several components changed | `toBuilder()` from that same `@Builder` |
| a builder default | a hand-declared `static class <Name>Builder` holding only that field's initial value |
| a read of a stateful class that cannot be a record | `@Getter` |

## Write by hand

Only code that validates, stamps or computes: `OrchestratorPaths`' validating constructor, `TaskState.withStatus`
stamping history.

## Never

| annotation | instead |
|------------|---------|
| `@Data`, `@Value`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor` | a record |
| `@EqualsAndHashCode`, `@ToString` | the record's own |
| `@NonNull` | `@Nullable` on what may be null; NullAway checks the rest |
| `@Singular`, `@Jacksonized`, `@SuperBuilder`, `@WithBy` | the record's `@Builder` and `@With` |
| `@SneakyThrows`, `@Cleanup`, `@Synchronized`, `@Locked` | the checked exception, try-with-resources, the lock in code |
| `@UtilityClass`, `@Delegate`, `@FieldDefaults`, `@Accessors`, `@Helper`, `@ExtensionMethod` | plain Java |
| `val`, `var` | the stated type |
| `@Log`, `@CustomLog` | `@Slf4j` |
| `@StandardException` | an exception with the constructors main calls |
| `@Tolerate` | nothing: no build check refuses it, so a review does |
