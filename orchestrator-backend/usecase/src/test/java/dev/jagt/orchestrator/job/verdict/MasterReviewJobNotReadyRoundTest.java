package dev.jagt.orchestrator.job.verdict;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.master.MasterVerdict;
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

  private TaskState back;

  private FakeMasterReviewJobWorld world;

  @BeforeEach
  void theRoundIsOnTheBoard() {
    world = new FakeMasterReviewJobWorld(root);
    back =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())));
    world.getState().putTask("ABC-1", back);
  }

  @Test
  void actsOnTheVerdictWrittenAboutTheRoundInsteadOfAskingAgain() {
    world
        .getReviews()
        .write(
            "ABC-1",
            back,
            new StoredReview(5, "", "", "", List.of(world.getAcceptanceReady())),
            "");
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("act", null, null, null, null);
    when(world.getConfig().load()).thenReturn(ConfigFile.defaults().withArbiter(master));
    TaskState written = world.getState().task("ABC-1").orElseThrow();

    world.getJob().run();

    verify(world.getVerdicts()).act(eq("ABC-1"), eq(written), any(MasterVerdict.class), eq(master));
    verify(world.getPanel(), never()).review(anyString(), any(), any());
  }

  @Test
  void keepsTheTickGoingWhenVerdictFindsTheTaskMovedOn() {
    when(world.getConfig().load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, null, null)));
    when(world.getVerdicts().act(anyString(), any(), any(), any()))
        .thenThrow(new TaskMovedOn("ABC-1"));
    world
        .getReviews()
        .write(
            "ABC-1",
            back,
            new StoredReview(5, "", "", "", List.of(world.getAcceptanceReady())),
            "");
    TaskState written = world.getState().task("ABC-1").orElseThrow();

    world.getJob().run();

    verify(world.getVerdicts()).act(eq("ABC-1"), eq(written), any(MasterVerdict.class), any());
  }

  @Test
  void asksAgainWhenTheOnlyVerdictWasAskedAboutAnEarlierHandBack() {
    world
        .getReviews()
        .write(
            "ABC-1",
            back,
            new StoredReview(3, "", "", "", List.of(world.getAcceptanceReady())),
            "");
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("act", null, null, null, null);
    when(world.getConfig().load()).thenReturn(ConfigFile.defaults().withArbiter(master));

    world.getJob().run();

    verify(world.getVerdicts(), never()).act(anyString(), any(), any(), any());
    verify(world.getPanel()).review("ABC-1", world.getState().task("ABC-1").orElseThrow(), master);
  }
}
