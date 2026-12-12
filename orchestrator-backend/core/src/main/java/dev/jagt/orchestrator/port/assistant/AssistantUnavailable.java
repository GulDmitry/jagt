package dev.jagt.orchestrator.port.assistant;

import dev.jagt.orchestrator.port.PortFailure;

/** A read refused unasked because the assistant's provider failed repeatedly; never "not found". */
public final class AssistantUnavailable extends PortFailure {

  private static final long serialVersionUID = 1L;

  private final String lastCause;

  public AssistantUnavailable(String lastCause) {
    super("assistant unavailable: " + lastCause);
    this.lastCause = lastCause;
  }

  public String lastCause() {
    return lastCause;
  }
}
