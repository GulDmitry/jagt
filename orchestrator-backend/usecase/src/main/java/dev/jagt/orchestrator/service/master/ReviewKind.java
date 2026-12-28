package dev.jagt.orchestrator.service.master;

public enum ReviewKind {
  READY,
  NOT_READY,
  /** A role asked; the human answers it through the session. */
  QUESTION,
  /** No role could read the round: jagt's own failure, nobody asked anything. */
  UNREAD;

  /** Whether a role read the round and judged it. */
  public boolean judged() {
    return this == READY || this == NOT_READY;
  }
}
