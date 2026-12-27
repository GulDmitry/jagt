package dev.jagt.orchestrator.job.tracker.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

class TrackerPostJobTest {

  private final TrackerPosts posts = mock(TrackerPosts.class);
  private final TrackerPostJob job = new TrackerPostJob(posts);

  @Test
  void theJobIsKnownByItsConfigKeyAndDescribed() {
    assertThat(job.id()).isEqualTo("tracker-post");
    assertThat(job.describe()).isNotBlank();
  }

  @Test
  void eachRunSendsThePostsThatAreDue() {
    job.run();

    verify(posts).sendDue();
  }
}
