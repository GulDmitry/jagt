package dev.jagt.orchestrator.task.observe;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * What one write to a record jagt keeps answers: it landed, it failed and says why, or what it was
 * for no longer exists. No caller maps a failed or dropped write to true or false.
 */
public sealed interface Writing {

  /** The worse of two writes in a run: a failed one, else a gone one, else a landed one. */
  default Writing and(Writing next) {
    boolean nextFailed = next instanceof Unwritten;
    return this instanceof Written || (this instanceof Gone && nextFailed) ? next : this;
  }

  /** Throws where this write failed, for a caller with no better answer than to fault. */
  default void orThrow(String what) {
    if (this instanceof Unwritten unwritten) {
      throw new UncheckedIOException(what, new IOException(unwritten.cause()));
    }
  }

  record Written() implements Writing {}

  record Unwritten(String cause) implements Writing {}

  /** What vanished, such as the worktree {@code done} removed; never a fault. */
  record Gone(String what) implements Writing {}
}
