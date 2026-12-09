package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.master.StoredReview;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterReviewJobTest {

  @TempDir private Path root;

  private FakeMasterReviewJobWorld world;

  @BeforeEach
  void masterReviewJobOverStateOnDisk() {
    world = new FakeMasterReviewJobWorld(root);
  }

  @Test
  void readsNoRoundWhileTheMasterIsOff() {
    world
        .getState()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
    when(world.getConfig().load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("off", null, null, null, null)));

    world.getJob().run();

    verify(world.getPanel(), never()).review(anyString(), any(), any());
  }

  @ParameterizedTest
  @CsvSource({"false,1", "true,0"})
  void handsRoundThatCameBackAndNobodyJudgedToTheMastersPanelOnceItsReviewBeforeTheShipHasRead(
      boolean preShipPending, int asked) {
    TaskState back =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.lastActiveAt(2_000L))
            .build();
    world.getState().putTask("ABC-1", back);
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("judge", null, null, null, null);
    when(world.getConfig().load()).thenReturn(ConfigFile.defaults().withArbiter(master));
    when(world.getPanel().preShipPending("ABC-1")).thenReturn(preShipPending);

    world.getJob().run();

    verify(world.getPanel(), times(asked)).review("ABC-1", back, master);
  }

  @Test
  void handsPlanToThePlanReadingPanelNotTheRoundReadingOne() {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
    world.getState().putTask("ABC-1", planned);
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("judge", null, null, null, null);
    when(world.getConfig().load()).thenReturn(ConfigFile.defaults().withArbiter(master));

    world.getJob().run();

    verify(world.getPanel()).plan("ABC-1", planned, master);
    verify(world.getPanel(), never()).review(anyString(), any(), any());
  }

  @Test
  void asksNothingAgainOfPlanWhoseQuestionWasAskedOverTheSameInputs() {
    TaskState planned =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.PLAN_PENDING).build();
    world.getState().putTask("ABC-1", planned);
    ConfigFile.ArbiterConfig master = new ConfigFile.ArbiterConfig("act", null, null, null, null);
    when(world.getConfig().load()).thenReturn(ConfigFile.defaults().withArbiter(master));
    when(world.getPanel().planAsked("ABC-1", planned)).thenReturn(true);

    world.getJob().run();

    verify(world.getPanel(), never()).plan(anyString(), any(), any());
  }

  @Test
  void readsNothingOfTaskTheSessionStillWorksOn() {
    world
        .getState()
        .putTask(
            "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(world.getConfig().load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, null, null)));

    world.getJob().run();

    verify(world.getPanel(), never()).review(anyString(), any(), any());
    verify(world.getPanel(), never()).plan(anyString(), any(), any());
  }

  @Test
  void leavesRoundWhoseQuestionTheMasterAnswersToTheAnswerNotTheReview() {
    TaskState asking =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.message("override the gate?").report(AgentReport.QUESTION))
            .build();

    boolean reviewable = MasterReviewJob.reviewable(asking, false, true);

    assertThat(reviewable).isFalse();
  }

  @Test
  void handsPlanNobodyReadYetToTheMaster() {
    TaskState planned =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
            .standing(sb -> sb.message("plan written"))
            .build();

    boolean reviewable = MasterReviewJob.reviewable(planned, false, true);

    assertThat(reviewable).isTrue();
  }

  @Test
  void readsPlanWhoseHandBackCarriesQuestionTheMasterAnswers() {
    TaskState planned =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING)
            .standing(sb -> sb.message("plan revised, approve?").report(AgentReport.QUESTION))
            .build();

    boolean reviewable = MasterReviewJob.reviewable(planned, false, true);

    assertThat(reviewable).isTrue();
  }

  @Test
  void settlesTheMastersSealAgainstTheVerdictFileOnEveryTick() throws Exception {
    TaskState sealed =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.lastActiveAt(2_000L))
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())));
    world.getState().putTask("ABC-1", sealed);
    world.getReviews().write("ABC-1", sealed, new StoredReview(5, "", "", "", List.of()), "");
    Files.delete(root.resolve(".jagt").resolve("master-review.json"));
    when(world.getConfig().load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, null, null)));

    world.getJob().run();

    assertThat(MasterPhase.of(world.getState().task("ABC-1").orElseThrow()))
        .isEqualTo(MasterPhase.STANDS_IN);
  }
}
