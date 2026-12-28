package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class SessionTurnBeatTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Test
  void openedTurnCountsItsDeadlineAgainKeepingTheAttemptsSpent() {
    TaskState nudged =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.beats(Map.of("SESSION_TURN", new StepBeat(1_000, 2_000, 1, 0, "1"))))
            .build();

    TaskState opened = REDUCER.turns().relayed(nudged, "silent", "digest", "", 9_000);

    assertThat(opened.standing().beats().get("SESSION_TURN"))
        .extracting(StepBeat::since, StepBeat::lastAt, StepBeat::attempts)
        .containsExactly(9_000L, 9_000L, 1);
  }

  @Test
  @Tag("scenario:cold-prompts/the-session-was-silent-after-its-own-report")
  void workingSessionCountsItsDeadlineAgainKeepingTheAttemptsSpent() {
    TaskState restarted =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.beats(Map.of("SESSION_TURN", new StepBeat(1_000, 2_000, 2, 0, "1"))))
            .build();

    TaskState working = REDUCER.turns().signed(restarted, new SessionSign.WorkStarted(), 9_000);

    assertThat(working.standing().beats().get("SESSION_TURN"))
        .extracting(StepBeat::since, StepBeat::lastAt, StepBeat::attempts)
        .containsExactly(1_000L, 9_000L, 2);
  }

  @ParameterizedTest
  @CsvSource({"IN_PROGRESS, IN_PROGRESS, false", "VERIFYING, REVIEW_PENDING, true"})
  @Tag("scenario:cold-prompts/the-session-was-silent-after-its-own-report")
  void reportLeavingTheStatusWhereItStoodKeepsTheAttemptsSpent(
      TaskStatus standing, TaskStatus reported, boolean verificationOwed) {
    TaskState restarted =
        TaskStateBuilder.of("api", "/wt", standing)
            .standing(sb -> sb.beats(Map.of("SESSION_TURN", new StepBeat(1_000, 2_000, 2, 0, "1"))))
            .build();

    TaskState answered =
        REDUCER.reduce(
            restarted, new TaskMove.Reported(reported, verificationOwed), "next", false, 9_000);

    assertThat(answered.standing().beats().get("SESSION_TURN"))
        .extracting(StepBeat::since, StepBeat::lastAt, StepBeat::attempts)
        .containsExactly(1_000L, 9_000L, 2);
  }

  static Stream<TaskEffect> answers() {
    return Stream.of(
        new TaskEffect.Lands(TaskStatus.REVIEW_PENDING),
        new TaskEffect.Lifts(),
        new TaskEffect.ClearsStop(),
        new TaskEffect.Escalates());
  }

  @ParameterizedTest
  @MethodSource("answers")
  @Tag("scenario:cold-prompts/the-session-resumes-and-falls-silent-again")
  void landedStatusOrLiftedStopStartsTheRowAfresh(TaskEffect answer) {
    TaskState stopped =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.beats(Map.of("SESSION_TURN", new StepBeat(1_000, 2_000, 2, 0, "1"))))
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.SILENT, 5_000, "session silent")))
            .build();
    TaskChart chart = mock(TaskChart.class);
    when(chart.effects(any(), any())).thenReturn(List.of(answer));

    TaskState answered =
        new TaskReducer(chart, _ -> {}, _ -> {}, _ -> {}, _ -> {})
            .reduce(stopped, new TaskMove.Lifted(), null, false, 9_000);

    assertThat(answered.standing().beats().get("SESSION_TURN"))
        .extracting(StepBeat::lastAt, StepBeat::attempts)
        .containsExactly(9_000L, 0);
  }

  @Test
  void otherEffectSpendsNoAttemptBack() {
    TaskState restarted =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.beats(Map.of("SESSION_TURN", new StepBeat(1_000, 2_000, 2, 0, "1"))))
            .build();
    TaskChart chart = mock(TaskChart.class);
    when(chart.effects(any(), any())).thenReturn(List.of(new TaskEffect.ResetsApproval()));

    TaskState written =
        new TaskReducer(chart, _ -> {}, _ -> {}, _ -> {}, _ -> {})
            .reduce(restarted, new TaskMove.Lifted(), null, false, 9_000);

    assertThat(written.standing().beats().get("SESSION_TURN"))
        .extracting(StepBeat::attempts)
        .isEqualTo(2);
  }
}
