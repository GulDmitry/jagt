package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerEventWrite;
import java.util.Optional;

/** The write {@code tracker.events} configures for one event, typed. */
public final class TrackerEventConfig {

  private TrackerEventConfig() {}

  /** Empty where the event is not configured or configures no write. */
  public static Optional<TrackerEventWrite> of(TrackerConfig tracker, TrackerEvent event) {
    if (tracker.events() == null) {
      return Optional.empty();
    }
    TrackerConfig.Event configured = tracker.events().get(event.id());
    if (configured == null) {
      return Optional.empty();
    }
    TrackerEventWrite typed =
        TrackerEventWrite.of(
            configured.transition() == null ? "" : configured.transition(),
            configured.comment() == null ? "" : configured.comment(),
            configured.mode() == null ? "" : configured.mode());
    return typed.write().isEmpty() ? Optional.empty() : Optional.of(typed);
  }
}
