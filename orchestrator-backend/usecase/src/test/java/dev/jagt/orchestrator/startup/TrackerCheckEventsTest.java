package dev.jagt.orchestrator.startup;

import static dev.jagt.orchestrator.job.tracker.TestTrackerConfigBuilder.trackerConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig.Event;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TrackerCheckEventsTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final TrackerCheck check = new TrackerCheck(configService, mock(TrackerWorkflow.class));

  @ParameterizedTest
  @CsvSource(
      value = {"null", "draft", "sometimes"},
      nullValues = "null")
  @Tag("scenario:tracker-events/a-done-event-in-draft-mode")
  void refusesDoneEventLeftToDraftBecauseNoApprovalCanWaitOnDroppedTask(String mode) {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("done", new Event("Done", "Landed", mode)))
                        .build()));

    assertThat(check.problems())
        .singleElement()
        .satisfies(problem -> {
          assertThat(problem.key()).isEqualTo("orchestrator.tracker.events.done.mode");
          assertThat(problem.text()).contains("orchestrator.tracker.events.done.mode", "post");
        });
  }

  @Test
  void acceptsDoneEventThatPosts() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("done", new Event("Done", "Landed", "post")))
                        .build()));

    assertThat(check.problems()).isEmpty();
  }

  @Test
  void acceptsDoneEventWritingNothingEvenInDraftMode() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("done", new Event(" ", null, "draft")))
                        .build()));

    assertThat(check.problems()).isEmpty();
  }

  @Test
  void acceptsEveryOtherEventInDraftMode() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("taken", new Event("In Progress", "Taken", null)))
                        .build()));

    assertThat(check.problems()).isEmpty();
  }

  @Test
  @Tag("scenario:tracker-events/an-event-that-would-never-write")
  void namesEventNoEventCarriesBecauseItWouldNeverWrite() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("finished", new Event("Done", "x", "post")))
                        .build()));

    assertThat(check.problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.tracker.events.finished");
  }
}
