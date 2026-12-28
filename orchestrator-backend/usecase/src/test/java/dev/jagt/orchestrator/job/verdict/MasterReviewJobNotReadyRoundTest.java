package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.master.TestMasterReviewBuilder.bareMasterReview;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterReviewJobNotReadyRoundTest {

  @TempDir private Path root;

  private ConfigService config;
  private MasterPanel panel;
  private MasterRuling verdicts;
  private StateService state;
  private MasterReview reviews;
  private MasterReviewJob job;
  private TaskState back;

  @BeforeEach
  void theRoundIsOnTheBoard() {
    config = mock(ConfigService.class);
    panel = mock(MasterPanel.class);
    verdicts = mock(MasterRuling.class);
    state = stateService().withRoot(root).build();
    reviews = new MasterReview(new ReviewSeal(state));
    job = new MasterReviewJob(state, config, panel, reviews, verdicts);
    back =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())));
    state.putTask("ABC-1", back);
  }

  @Test
  void actsOnTheVerdictWrittenAboutTheRoundInsteadOfAskingAgain() {
    reviews.write("ABC-1", back, bareMasterReview().withRound(5).build(), "");
    ConfigFile.ArbiterConfig master =
        new ConfigFile.ArbiterConfig(
            "act", null, null, List.of("scope", "plan", "replan", "deploy", "revert"), null);
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(master));
    TaskState written = state.task("ABC-1").orElseThrow();
    when(verdicts.act(eq("ABC-1"), eq(written), any(MasterVerdict.class), eq(master)))
        .thenReturn(Acted.moved());

    job.run();

    verify(verdicts).act(eq("ABC-1"), eq(written), any(MasterVerdict.class), eq(master));
    verify(panel, never()).review(anyString(), any(), any());
  }

  @Test
  void endsTheRunForTheRunnerWhenVerdictFindsTheTaskMovedOn() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, null, null)));
    when(verdicts.act(anyString(), any(), any(), any())).thenThrow(new TaskMovedOn("ABC-1"));
    reviews.write("ABC-1", back, bareMasterReview().withRound(5).build(), "");
    TaskState written = state.task("ABC-1").orElseThrow();

    assertThatThrownBy(job::run).isInstanceOf(TaskMovedOn.class);

    verify(verdicts).act(eq("ABC-1"), eq(written), any(MasterVerdict.class), any());
  }

  @Test
  void asksAgainWhenTheOnlyVerdictWasAskedAboutAnEarlierHandBack() {
    reviews.write("ABC-1", back, bareMasterReview().withRound(3).build(), "");
    ConfigFile.ArbiterConfig master =
        new ConfigFile.ArbiterConfig(
            "act", null, null, List.of("scope", "plan", "replan", "deploy", "revert"), null);
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(master));

    job.run();

    verify(verdicts, never()).act(anyString(), any(), any(), any());
    verify(panel).review("ABC-1", state.task("ABC-1").orElseThrow(), master);
  }
}
