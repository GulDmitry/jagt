package dev.jagt.orchestrator.job.host;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.ReleaseFeed;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Optional;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReleaseFeedReadTest {

  private final ReleaseFeed feed = mock(ReleaseFeed.class);
  private final Reach reach = mock(Reach.class);
  private final Consumer<Optional<String>> onRead = mock();
  private final ReleaseFeedRead read = new ReleaseFeedRead(feed, reach);

  @BeforeEach
  void feedNamedByItsDriverAndHost() {
    when(feed.driver()).thenReturn("github");
    when(feed.host()).thenReturn("releases.example.invalid");
  }

  @Test
  void handsOverThePublishedVersionAndMarksTheFeedReached() {
    when(feed.latest()).thenReturn(new Reading.Read<>("0.25.0"));

    read.latest(onRead);

    verify(onRead).accept(Optional.of("0.25.0"));
    verify(reach).reached("github", "releases.example.invalid");
  }

  @Test
  void handsOverNothingYetMarksTheFeedReachedWhenNoReleaseIsPublished() {
    when(feed.latest()).thenReturn(new Reading.Gone<>());

    read.latest(onRead);

    verify(onRead).accept(Optional.empty());
    verify(reach).reached("github", "releases.example.invalid");
  }

  @Test
  void handsOverNothingAndMarksTheFeedLostWhenItCouldNotBeRead() {
    when(feed.latest()).thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    read.latest(onRead);

    verify(onRead, never()).accept(any());
    verify(reach, never()).reached("github", "releases.example.invalid");
    verify(reach).marked(any(ReachLost.class));
  }
}
