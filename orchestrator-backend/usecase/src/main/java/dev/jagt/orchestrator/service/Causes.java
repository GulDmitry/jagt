package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.protocol.NoCause;
import java.util.Objects;

/** A failure as a log line's cause: never null, never blank. */
public final class Causes {

  /** What a failure reports where its writer named no cause. */
  public static final String UNNAMED = "no cause was reported";

  private Causes() {}

  /** {@code said} unless it is blank or says none: a failure always carries a cause. */
  public static String named(String said) {
    return NoCause.says(said) ? UNNAMED : said;
  }

  /** Its message on one line, else its type's name. */
  public static String of(Throwable failure) {
    String message = failure.getMessage();
    return message == null || message.isBlank()
        ? failure.getClass().getSimpleName()
        : Objects.requireNonNull(OneLine.clipped(message));
  }
}
