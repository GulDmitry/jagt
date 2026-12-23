package dev.jagt.orchestrator.task.ticket;

/**
 * A work item's text as a model copied it, with the tracker's own marks of its last change: equal
 * non-empty {@code fingerprint}s mean the item did not change, whatever wording the copies have. An
 * empty one means the tracker showed none.
 */
public record TicketCopy(String text, String fingerprint) {

  public TicketCopy {
    fingerprint = fingerprint == null ? "" : fingerprint.strip();
  }
}
