package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.TestWatchdogTaskBuilder.watchedTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class WatchdogServiceSilenceTest {

  @TempDir private Path root;

  private WatchdogWorldModel world;

  @BeforeEach
  void givenWindowReadAsUnread() {
    world = new WatchdogWorldModel(root);
    world.readsAsUnread();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"NEW", "IN_PROGRESS", "SHIPPING"})
  void recordsTheSilenceWhenAnAgentStoppedInStatusItShouldBeWorkingIn(TaskStatus status) {
    world.getState().putTask("ABC-1", watchedTask().withStatus(status).build());
    world.signed("ABC-1", new SessionSign.Ended(null), 5_000);

    world.getWatchdog().run();

    assertThat(
            world
                .getState()
                .task("ABC-1")
                .orElseThrow()
                .round()
                .toldOrNone()
                .has(ToldOnce.Kind.SILENCE))
        .isTrue();
  }

  @Test
  void endsFreshSessionWhoseCliExitedBeforeItsFirstRead() {
    world.getState().putTask("ABC-1", watchedTask().withStatus(TaskStatus.NEW).build());
    world.getState().updateTask("ABC-1", world.getTurns()::sessionStartedOver);

    world.getWatchdog().ended("ABC-1", "Error: bad config");

    assertThat(SessionPhase.silentBecause(world.getState().task("ABC-1").orElseThrow()))
        .isEqualTo("the session ended: Error: bad config");
  }

  @Test
  void recordsNoSilenceOfAnEndedSessionWhoseStatusIdlesByDesign() {
    world.getState().putTask("ABC-1", watchedTask().withStatus(TaskStatus.REVIEW_PENDING).build());
    world.signed("ABC-1", new SessionSign.Ended(null), 5_000);

    world.getWatchdog().run();

    assertThat(world.getState().task("ABC-1").orElseThrow().round().toldOrNone().isEmpty())
        .isTrue();
  }

  @Test
  void recordsNoSilenceOfSessionThatToldJagtItWaitsOnDependency() {
    world
        .getState()
        .putTask(
            "ABC-1", watchedTask().withMessage("db down").withReport(AgentReport.WAIT).build());
    world.signed("ABC-1", new SessionSign.Ended(null), 5_000);

    world.getWatchdog().run();

    assertThat(world.getState().task("ABC-1").orElseThrow().round().toldOrNone().isEmpty())
        .isTrue();
  }

  @Test
  void recordsNoSilenceOfAnAgentThatHadAlreadyAsked() {
    world
        .getState()
        .putTask(
            "ABC-1",
            watchedTask().withMessage("which database").withReport(AgentReport.QUESTION).build());
    world.signed("ABC-1", new SessionSign.TurnEnded(null), 1_000);

    world.getWatchdog().run();

    assertThat(world.getState().task("ABC-1").orElseThrow().round().toldOrNone().isEmpty())
        .isTrue();
  }

  @Test
  void recordsNoSilenceOfAnAgentWhosePromptTheScreenRaisedWithNoHookAfter() {
    world.getState().putTask("ABC-1", watchedTask().withReport(AgentReport.PERMISSION).build());

    world.getWatchdog().run();

    assertThat(world.getState().task("ABC-1").orElseThrow().round().toldOrNone().isEmpty())
        .isTrue();
  }

  @Test
  void recordsSilenceOfDeadSessionEvenWhereTheQuestionItAskedIsStillUnanswered() {
    world
        .getState()
        .putTask(
            "ABC-1",
            watchedTask().withMessage("which database").withReport(AgentReport.QUESTION).build());
    world.signed("ABC-1", new SessionSign.Ended(null), 5_000);

    world.getWatchdog().run();

    assertThat(
            world
                .getState()
                .task("ABC-1")
                .orElseThrow()
                .round()
                .toldOrNone()
                .has(ToldOnce.Kind.SILENCE))
        .isTrue();
  }
}
