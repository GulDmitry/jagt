package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PanelReviewRunTest {

  private final Judgement ready =
      new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);
  private final ConfigFile.ArbiterConfig act =
      new ConfigFile.ArbiterConfig("act", null, null, null, null);
  private final ConfigFile.ArbiterConfig judge =
      new ConfigFile.ArbiterConfig("judge", null, null, null, null);
  private final QuotedRound emptyRead = new QuotedRound("", "", "", "", List.of(), "");

  @TempDir private Path worktree;
  @TempDir private Path stateRoot;

  private final RoleYields yields = mock(RoleYields.class);
  private final RoundSources sources = mock(RoundSources.class, RETURNS_DEEP_STUBS);
  private final MasterBriefs briefs = mock(MasterBriefs.class);
  private final ChargedReviews reviews = mock(ChargedReviews.class);

  private TaskState reviewPending;
  private PanelReview panel;

  @BeforeEach
  void wirePanel() {
    when(reviews.review(eq("ABC-1"), any())).thenReturn(ready);
    when(briefs.author()).thenReturn("");
    reviewPending =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(sources.quotes().round("ABC-1", reviewPending)).thenReturn(Optional.of(emptyRead));
    MasterReview stored =
        new MasterReview(new ReviewSeal(stateService().withRoot(stateRoot).build()));
    panel = new PanelReview(reviews, briefs, sources, stored, yields);
  }

  @Nested
  class RolesInParallel {

    @Test
    void startsTheOtherRolesOnlyOnceTheFirstHasAnswered() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(
              Optional.of(
                  """
                  | role | question |
                  | chaplain | should it exist |
                  | developer | is the code right |\
                  """));
      CountDownLatch developerStarted = new CountDownLatch(1);
      when(reviews.review(eq("ABC-1"), argThat(round -> round.prompt().contains("chaplain"))))
          .thenAnswer(_ ->
              Judgement.failed(
                  "developer started: " + developerStarted.await(300, TimeUnit.MILLISECONDS)));
      when(reviews.review(eq("ABC-1"), argThat(round -> round.prompt().contains("developer"))))
          .thenAnswer(_ -> {
            developerStarted.countDown();
            return Judgement.failed("stopped");
          });

      panel.review("ABC-1", reviewPending, judge);

      assertThat(worktree.resolve(MasterReview.FILE))
          .content()
          .contains("developer started: false");
    }

    @Test
    void writesNoVerdictOnRoundWhoseReadStoppedWithJagt() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| role | question |\n| QA | is it tested |"));
      when(reviews.review(eq("ABC-1"), any())).thenThrow(new Processes.Stopped(List.of("claude")));

      assertThatThrownBy(() -> panel.review("ABC-1", reviewPending, judge))
          .isInstanceOf(Processes.Stopped.class);

      assertThat(worktree.resolve(MasterReview.FILE)).doesNotExist();
    }
  }

  @Nested
  class ReviewLog {

    @Test
    void namesWhyAndOverWhatRoundWasReadInTheLog() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.fingerprints().inputs("ABC-1", reviewPending)).thenReturn(Optional.of("in1"));
      when(sources.fingerprints().trigger(reviewPending, "in1")).thenReturn("retry");
      when(sources.fingerprints().fingerprint(reviewPending, "in1")).thenReturn("fp1");
      when(sources.quotes().round("ABC-1", reviewPending)).thenReturn(Optional.empty());
      try (FakeLogCapture log = new FakeLogCapture(PanelReview.class)) {

        panel.review("ABC-1", reviewPending, act);

        assertThat(log.events())
            .filteredOn(event -> "master review asked".equals(event.getMessage()))
            .flatExtracting(ILoggingEvent::getKeyValuePairs)
            .extracting(pair -> pair.key + "=" + pair.value)
            .contains("trigger=retry", "fingerprint=fp1");
      }
    }

    @Test
    void stopsAndSaysNothingWasWrittenWhereTheCallerIsInterruptedMidRound() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      CountDownLatch stillReviewing = new CountDownLatch(1);
      when(reviews.review(eq("ABC-1"), any()))
          .thenAnswer(_ -> {
            stillReviewing.await(2, TimeUnit.SECONDS);
            return ready;
          });
      Thread.currentThread().interrupt();

      Writing written = panel.review("ABC-1", reviewPending, act);

      assertThat(Thread.interrupted()).isTrue();
      assertThat(written).isInstanceOf(Writing.Unwritten.class);
      assertThat(worktree.resolve(MasterReview.FILE)).doesNotExist();
    }
  }
}
