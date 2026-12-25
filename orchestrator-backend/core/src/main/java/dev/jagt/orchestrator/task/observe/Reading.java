package dev.jagt.orchestrator.task.observe;

/**
 * What one read of an outside source answers: the fact, a source that could not be read, one that
 * refused the credential, or one that holds nothing. No caller maps an unread answer to true, false
 * or empty.
 */
public sealed interface Reading<T> {

  record Read<T>(T value) implements Reading<T> {}

  record Unreadable<T>(Observation.Cause cause) implements Reading<T> {}

  /** The seam whose credential the source rejected; never the credential. */
  record Refused<T>(String seam) implements Reading<T> {}

  record Gone<T>() implements Reading<T> {}
}
