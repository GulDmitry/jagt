package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The items intake may start now: none while it is paused, else what the tracker has ready. */
@Component
@RequiredArgsConstructor
public class IntakeQueue {

  private final IntakeCandidates candidates;
  private final IntakeHistory history;
  private final IntakePause pause;

  public Optional<List<IntakeCandidates.Ready>> waiting(TrackerConfig tracker) {
    if (pause.holds(tracker)) {
      return Optional.of(List.of());
    }
    return candidates.waiting(history.held());
  }
}
