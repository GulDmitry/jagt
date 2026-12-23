package dev.jagt.orchestrator.task.ticket;

import java.util.List;

/**
 * A work item's text as a model copied it, with the tracker's own marks of its last change: equal
 * non-empty {@code fingerprint}s mean the item did not change, whatever wording the copies have. An
 * empty one means the tracker showed none. {@code attachmentTypes} are the file types of the item's
 * attachments, empty where it has none or the tracker showed none.
 */
public record TicketCopy(String text, String fingerprint, List<String> attachmentTypes) {

  public TicketCopy {
    fingerprint = fingerprint == null ? "" : fingerprint.strip();
    attachmentTypes = attachmentTypes == null ? List.of() : List.copyOf(attachmentTypes);
  }

  public TicketCopy(String text, String fingerprint) {
    this(text, fingerprint, List.of());
  }
}
