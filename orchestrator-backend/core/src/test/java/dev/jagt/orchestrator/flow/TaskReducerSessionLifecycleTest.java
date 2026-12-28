package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class TaskReducerSessionLifecycleTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Test
  void clearsPermissionTheSignStampedWhenWorkStartsAgain() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState asked =
        REDUCER
            .turns()
            .signed(
                task,
                new SessionSign.Asked("needs your permission", SessionSign.Asked.Channel.HOOK),
                1_000);

    TaskState started = REDUCER.turns().signed(asked, new SessionSign.WorkStarted(), 2_000);

    assertThat(asked.standing().report()).isEqualTo(AgentReport.PERMISSION);
    assertThat(started.standing().report()).isEqualTo(AgentReport.PLAIN);
  }

  @Test
  void keepsPermissionTheSessionSaidItselfWhenWorkStartsAgain() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.PERMISSION))
            .build();
    TaskState asked =
        REDUCER
            .turns()
            .signed(
                task,
                new SessionSign.Asked("needs your permission", SessionSign.Asked.Channel.HOOK),
                1_000);

    TaskState started = REDUCER.turns().signed(asked, new SessionSign.WorkStarted(), 2_000);

    assertThat(started.standing().report()).isEqualTo(AgentReport.PERMISSION);
  }

  @Test
  void keepsPermissionTheSessionReportedAfterPromptStampedItWhenWorkStartsAgain() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState asked =
        REDUCER
            .turns()
            .signed(
                task,
                new SessionSign.Asked("needs your permission", SessionSign.Asked.Channel.HOOK),
                1_000);
    TaskState reported = REDUCER.turns().signed(asked, new SessionSign.Reported(), 2_000);

    TaskState started = REDUCER.turns().signed(reported, new SessionSign.WorkStarted(), 3_000);

    assertThat(started.standing().report()).isEqualTo(AgentReport.PERMISSION);
  }

  @Test
  void leavesQuestionTheSessionSaidWhenPromptIsReported() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.QUESTION))
            .build();

    TaskState asked =
        REDUCER
            .turns()
            .signed(
                task,
                new SessionSign.Asked("needs your permission", SessionSign.Asked.Channel.SCREEN),
                1_000);

    assertThat(asked.standing().report()).isEqualTo(AgentReport.QUESTION);
  }

  @Test
  void keepsTurnFailureWhenAnIdleNoticeFollowsIt() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState failed =
        REDUCER.turns().signed(task, new SessionSign.TurnFailed("overloaded"), 1_000);

    TaskState noticed = REDUCER.turns().signed(failed, new SessionSign.TurnEnded(null), 2_000);

    assertThat(Liveness.phase(noticed.work().session())).isEqualTo(SessionPhase.FAILED);
    assertThat(Objects.requireNonNull(noticed.work().session().halt()).cause())
        .isEqualTo("overloaded");
  }

  @Test
  void endsTurnFailureWhenTheSessionRestarts() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState failed =
        REDUCER.turns().signed(task, new SessionSign.TurnFailed("overloaded"), 1_000);

    TaskState restarted =
        REDUCER.turns().signed(failed, new SessionSign.Restarted("compact"), 2_000);

    assertThat(Liveness.phase(restarted.work().session())).isEqualTo(SessionPhase.IDLE);
  }

  @Test
  void worksAgainWhenFailedSessionStartsWork() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState failed =
        REDUCER.turns().signed(task, new SessionSign.TurnFailed("overloaded"), 1_000);

    TaskState started = REDUCER.turns().signed(failed, new SessionSign.WorkStarted(), 2_000);

    assertThat(Liveness.phase(started.work().session())).isEqualTo(SessionPhase.WORKING);
    assertThat(started.work().session().workStartedAt()).isEqualTo(2_000);
  }

  @Test
  void isGoneWithItsReasonWhenTheSessionEnds() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();

    TaskState ended =
        REDUCER.turns().signed(task, new SessionSign.Ended("prompt_input_exit"), 1_000);

    assertThat(Liveness.phase(ended.work().session())).isEqualTo(SessionPhase.GONE);
    assertThat(Objects.requireNonNull(ended.work().session().halt()).cause())
        .isEqualTo("prompt_input_exit");
  }

  @Test
  void keepsTheLogFileSessionNamedWithoutMovingItsPhase() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState idle = REDUCER.turns().signed(task, new SessionSign.TurnEnded(null), 1_000);

    TaskState named =
        REDUCER.turns().signed(idle, new SessionSign.LogNamed("/logs/s.jsonl"), 2_000);

    assertThat(named.work().session().log()).isEqualTo("/logs/s.jsonl");
    assertThat(named.work().session().idleSince()).isEqualTo(1_000);
    assertThat(Liveness.phase(named.work().session())).isEqualTo(SessionPhase.IDLE);
  }

  @Test
  void isIdleWhenTurnEndsWhileWorking() {
    TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState working = REDUCER.turns().signed(task, new SessionSign.WorkStarted(), 1_000);

    TaskState idle =
        REDUCER.turns().signed(working, new SessionSign.TurnEnded("/logs/s.jsonl"), 2_000);

    assertThat(Liveness.phase(idle.work().session())).isEqualTo(SessionPhase.IDLE);
    assertThat(idle.work().session().log()).isEqualTo("/logs/s.jsonl");
  }
}
