package dev.jagt.orchestrator.surface.mcp.refusal;

import java.util.Locale;
import lombok.RequiredArgsConstructor;

/** What a failed call tells the agent to do next, read off what the handler threw. */
@RequiredArgsConstructor
public enum ToolFailure {

  /** The call itself is wrong: correct it and send it again. */
  VALIDATION(false),
  /**
   * The world refused — a branch held, a conflict, nothing to deploy. The same call will not pass.
   */
  BUSINESS(false),
  PERMISSION(false),
  TRANSIENT(true);

  private final boolean retryable;

  public boolean retryable() {
    return retryable;
  }

  public String wire() {
    return name().toLowerCase(Locale.ROOT);
  }
}
