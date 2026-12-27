package dev.jagt.orchestrator.task.observe;

import java.util.Locale;
import java.util.function.Function;

/**
 * What one read of an outside source answers: the fact, a source that could not be read, one that
 * refused the credential, or one that holds nothing. No caller maps an unread answer to true, false
 * or empty.
 */
public sealed interface Reading<T> {

  /** What a log or a refusal says of this read: never the fact, never a credential. */
  String words();

  /** The next read on the fact this one holds; any other answer passes on unchanged. */
  <U> Reading<U> then(Function<T, Reading<U>> next);

  record Read<T>(T value) implements Reading<T> {

    @Override
    public String words() {
      return "read";
    }

    @Override
    public <U> Reading<U> then(Function<T, Reading<U>> next) {
      return next.apply(value);
    }
  }

  /** {@code detail} is the source's own failure sentence, empty where it gave none. */
  record Unreadable<T>(Observation.Cause cause, String detail) implements Reading<T> {

    public Unreadable(Observation.Cause cause) {
      this(cause, "");
    }

    @Override
    public String words() {
      String words = "unreadable, " + cause.name().toLowerCase(Locale.ROOT);
      return detail.isEmpty() ? words : words + ": " + detail;
    }

    @Override
    public <U> Reading<U> then(Function<T, Reading<U>> next) {
      return new Unreadable<>(cause, detail);
    }
  }

  /** The seam whose credential the source rejected; never the credential. */
  record Refused<T>(String seam) implements Reading<T> {

    @Override
    public String words() {
      return seam + " refused the credential";
    }

    @Override
    public <U> Reading<U> then(Function<T, Reading<U>> next) {
      return new Refused<>(seam);
    }
  }

  record Gone<T>() implements Reading<T> {

    @Override
    public String words() {
      return "gone";
    }

    @Override
    public <U> Reading<U> then(Function<T, Reading<U>> next) {
      return new Gone<>();
    }
  }
}
