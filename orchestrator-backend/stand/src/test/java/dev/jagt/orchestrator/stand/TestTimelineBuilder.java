package dev.jagt.orchestrator.stand;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import lombok.With;

@With
public record TestTimelineBuilder(String lastStatus, Duration stalledFor, boolean conflictRelayed) {

  public static TestTimelineBuilder timeline() {
    return new TestTimelineBuilder("IN_PROGRESS", Duration.ZERO, false);
  }

  public Timeline build() {
    Timeline timeline = mock(Timeline.class);
    LatestTask latest = mock(LatestTask.class);
    RelayTally relays = mock(RelayTally.class);
    when(timeline.latest()).thenReturn(latest);
    when(timeline.relays()).thenReturn(relays);
    when(latest.lastOwner()).thenReturn("YOU");
    when(latest.lastStatus()).thenReturn(lastStatus);
    when(timeline.stalledFor(stalledFor)).thenReturn(true);
    when(relays.relayed("conflict")).thenReturn(conflictRelayed);
    return timeline;
  }
}
