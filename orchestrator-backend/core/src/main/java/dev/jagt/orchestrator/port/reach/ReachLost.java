package dev.jagt.orchestrator.port.reach;

import java.util.List;

/**
 * A party jagt cannot reach at all: {@code driver} on {@code host}, what {@code said} so, and the
 * command that {@code fix}es it where one exists, empty otherwise. {@code retryAt} is epoch millis
 * of the next read that probes, zero where none is scheduled.
 */
public record ReachLost(
    String driver, String host, List<String> fix, String said, long retryAt, Scope scope) {

  public ReachLost(String driver, String host, List<String> fix, String said) {
    this(driver, host, fix, said, 0L, Scope.defaults());
  }

  public ReachLost {
    fix = fix == null ? List.of() : List.copyOf(fix);
  }

  public ReachLost withRetryAt(long value) {
    return new ReachLost(driver, host, fix, said, value, scope);
  }

  public ReachLost withProject(String value) {
    return new ReachLost(
        driver, host, fix, said, retryAt, new Scope(scope.need(), value, scope.variable()));
  }

  public ReachLost withVariable(String value) {
    return new ReachLost(
        driver, host, fix, said, retryAt, new Scope(scope.need(), scope.project(), value));
  }

  public ReachLost withNeed(ReachNeed value) {
    return new ReachLost(
        driver, host, fix, said, retryAt, new Scope(value, scope.project(), scope.variable()));
  }

  public String key() {
    String pair = driver + "@" + host;
    return scope.project().isBlank() ? pair : scope.project() + "/" + pair;
  }

  /**
   * Which project's read lost the reach and the environment variable its credential comes from;
   * both blank where none applies.
   */
  public record Scope(ReachNeed need, String project, String variable) {

    public static Scope defaults() {
      return new Scope(ReachNeed.NEEDED, "", "");
    }
  }
}
