package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.service.master.RoleRead;
import dev.jagt.orchestrator.service.master.StoredReview;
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
  private RoleRead acceptanceReady;
  private StateService state;
  private MasterReview reviews;
  private MasterReviewJob job;
  private TaskState back;

  @BeforeEach
  void theRoundIsOnTheBoard() {
    config = mock(ConfigService.class);
    panel = mock(MasterPanel.class);
    verdicts = mock(MasterRuling.class);
    acceptanceReady =
        new RoleRead(
            "acceptance",
            new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE));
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
    reviews.write("ABC-1", back, new StoredReview(5, "", "", "", List.of(acceptanceReady)), "");
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("act", null, null, null, null);
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(master));
    TaskState written = state.task("ABC-1").orElseThrow();

    job.run();

    verify(verdicts).act(eq("ABC-1"), eq(written), any(MasterVerdict.class), eq(master));
    verify(panel, never()).review(anyString(), any(), any());
  }

  @Test
  void keepsTheTickGoingWhenVerdictFindsTheTaskMovedOn() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, null, null)));
    when(verdicts.act(anyString(), any(), any(), any())).thenThrow(new TaskMovedOn("ABC-1"));
    reviews.write("ABC-1", back, new StoredReview(5, "", "", "", List.of(acceptanceReady)), "");
    TaskState written = state.task("ABC-1").orElseThrow();

    job.run();

    verify(verdicts).act(eq("ABC-1"), eq(written), any(MasterVerdict.class), any());
  }

  @Test
  void asksAgainWhenTheOnlyVerdictWasAskedAboutAnEarlierHandBack() {
    reviews.write("ABC-1", back, new StoredReview(3, "", "", "", List.of(acceptanceReady)), "");
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("act", null, null, null, null);
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(master));

    job.run();

    verify(verdicts, never()).act(anyString(), any(), any(), any());
    verify(panel).review("ABC-1", state.task("ABC-1").orElseThrow(), master);
  }
}
