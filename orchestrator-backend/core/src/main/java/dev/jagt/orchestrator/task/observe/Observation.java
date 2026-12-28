package dev.jagt.orchestrator.task.observe;

/**
 * A fact read from outside, typed; every observation type has an unread variant carrying a cause.
 */
@FunctionalInterface
public interface Observation {

  Coverage coverage();

  default boolean isWhole() {
    return coverage().isWhole();
  }

  enum Cause {
    FAILED,
    CAPPED,
    UNPARSED,
    UNREACHED
  }

  record Unread(Cause cause) implements Observation {

    @Override
    public Coverage coverage() {
      return Coverage.NONE;
    }
  }
}
