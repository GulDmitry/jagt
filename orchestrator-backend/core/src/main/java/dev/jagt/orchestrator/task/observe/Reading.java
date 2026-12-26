package dev.jagt.orchestrator.task.observe;

import java.util.Locale;

/**
 * What one read of an outside source answers: the fact, a source that could not be read, one that
 * refused the credential, or one that holds nothing. No caller maps an unread answer to true, false
 * or empty.
 */
public sealed interface Reading<T> {

  /** What a log or a refusal says of this read: never the fact, never a credential. */
  String words();

  record Read<T>(T value) implements Reading<T> {

    @Override
    public String words() {
      return "read";
    }
  }

  record Unreadable<T>(Observation.Cause cause) implements Reading<T> {

    @Override
    public String words() {
      return "unreadable, " + cause.name().toLowerCase(Locale.ROOT);
    }
  }

  /** The seam whose credential the source rejected; never the credential. */
  record Refused<T>(String seam) implements Reading<T> {

    @Override
    public String words() {
      return seam + " refused the credential";
    }
  }

  record Gone<T>() implements Reading<T> {

    @Override
    public String words() {
      return "gone";
    }
  }
}
