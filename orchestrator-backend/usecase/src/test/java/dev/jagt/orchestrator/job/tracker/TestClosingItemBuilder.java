package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.task.ticket.TicketFacts;
import lombok.With;

@With
public record TestClosingItemBuilder(String key, String trackerStatus) {

  public static TestClosingItemBuilder closingItem() {
    return new TestClosingItemBuilder("ABC-42", "Ready for Stage");
  }

  public TicketFacts build() {
    return TicketFacts.defaults()
        .withExists(true)
        .withKey(key)
        .withTitle("Widget")
        .withUrl("https://tracker/" + key)
        .withTrackerStatus(trackerStatus);
  }
}
