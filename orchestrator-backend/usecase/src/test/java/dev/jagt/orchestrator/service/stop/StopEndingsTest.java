package dev.jagt.orchestrator.service.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class StopEndingsTest {

  private final Clock clock = new FakeClock(Instant.ofEpochMilli(100_000_000));

  private final TaskState polling =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();

  @TempDir private Path root;

  private StateService state;
  private TaskStops stops;
  private StopEndings endings;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    stops = taskStops().withRoot(root).build(state, clock);
    endings = taskStops().withRoot(root).endings(state, clock);
  }

  @ParameterizedTest
  @CsvSource({"INFRA,GREEN", "INFRA,RUNNING", "INFRA,NONE", "CHECKS,GREEN", "CHECKS,RUNNING"})
  void endsStopAnOutsideConditionSetOnReadThatListsTheChecksNotRed(
      TaskStop.Trigger trigger, Pipeline read) {
    state.putTask("ABC-42", polling);
    stops.stop("ABC-42", trigger, "host down");

    Optional<TaskStop> ended = endings.endOnRead("ABC-42", read);

    assertThat(ended).map(TaskStop::trigger).contains(trigger);
    assertThat(stops.stopped("ABC-42")).isFalse();
  }

  @ParameterizedTest
  @CsvSource({
    "INFRA,RED",
    "INFRA,UNKNOWN",
    "CHECKS,RED",
    "CHECKS,UNKNOWN",
    "PACE,GREEN",
    "UNCHANGED_FAILURE,GREEN",
    "WAIT,RUNNING"
  })
  void keepsStopWhereTheReadIsRedOrUnreadOrTheStopIsForJudgement(
      TaskStop.Trigger trigger, Pipeline read) {
    state.putTask("ABC-42", polling);
    stops.stop("ABC-42", trigger, "host down");

    Optional<TaskStop> ended = endings.endOnRead("ABC-42", read);

    assertThat(ended).isEmpty();
    assertThat(stops.stopped("ABC-42")).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
    "INFRA,GONE,false",
    "CHECKS,GONE,false",
    "INFRA,UNREADABLE,true",
    "CHECKS,NO_MR,false",
    "INFRA,NO_MR,false",
    "PACE,GONE,true"
  })
  void endsStopOnRefusedReadOnlyWhereTheRequestIsGone(
      TaskStop.Trigger trigger, ReviewSweepService.SweepResult.Kind refusal, boolean stands) {
    state.putTask("ABC-42", polling);
    stops.stop("ABC-42", trigger, "host down");

    endings.endOnRefusal("ABC-42", refusal, "");

    assertThat(stops.stopped("ABC-42")).isEqualTo(stands);
  }

  @Test
  void endsStopWhereTheRequestItWasCountedOnIsGone() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .work(wb ->
                wb.stop(
                    new TaskStop(TaskStop.Trigger.INFRA, 1, "host down")
                        .countedOn(List.of("http://mr/A"))))
            .build());

    endings.endOnRefusal("ABC-42", ReviewSweepService.SweepResult.Kind.GONE, "http://mr/A");

    assertThat(stops.stopped("ABC-42")).isFalse();
  }

  @Test
  void keepsStopCountedOnOneRequestWhereAnotherRequestOfTheTaskIsGone() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .work(wb ->
                wb.stop(
                    new TaskStop(TaskStop.Trigger.INFRA, 1, "host down")
                        .countedOn(List.of("http://mr/A"))))
            .build());

    endings.endOnRefusal("ABC-42", ReviewSweepService.SweepResult.Kind.GONE, "http://mr/B");

    assertThat(stops.stopped("ABC-42")).isTrue();
  }

  @ParameterizedTest
  @MethodSource("endsOnTheConditionThatEndsTheTrigger")
  void returnsTheStopAnEndingConditionEnded(
      TaskStop.Trigger trigger, Function<StopEndings, Optional<TaskStop>> ending) {
    state.putTask("ABC-42", polling);
    stops.stop("ABC-42", trigger, "down");

    Optional<TaskStop> ended = ending.apply(endings);

    assertThat(ended).map(TaskStop::trigger).contains(trigger);
    assertThat(stops.stopped("ABC-42")).isFalse();
  }

  static Stream<Arguments> endsOnTheConditionThatEndsTheTrigger() {
    return Stream.of(
        Arguments.of(
            TaskStop.Trigger.DEPLOY_UNREAD,
            (Function<StopEndings, Optional<TaskStop>>)
                endings -> endings.endOnDeployRead("ABC-42")),
        Arguments.of(
            TaskStop.Trigger.ACCEPTANCE_UNREAD,
            (Function<StopEndings, Optional<TaskStop>>)
                endings -> endings.endOnInputRead("ABC-42")),
        Arguments.of(
            TaskStop.Trigger.BASE_RED,
            (Function<StopEndings, Optional<TaskStop>>)
                endings -> endings.endOnVerifyRead("ABC-42")),
        Arguments.of(
            TaskStop.Trigger.WAIT,
            (Function<StopEndings, Optional<TaskStop>>) endings -> endings.endOnReport("ABC-42")),
        Arguments.of(
            TaskStop.Trigger.UNOWNED,
            (Function<StopEndings, Optional<TaskStop>>) endings -> endings.endOnReport("ABC-42")),
        Arguments.of(
            TaskStop.Trigger.UNOWNED,
            (Function<StopEndings, Optional<TaskStop>>) endings -> endings.endOnOwned("ABC-42")),
        Arguments.of(
            TaskStop.Trigger.INFRA,
            (Function<StopEndings, Optional<TaskStop>>)
                endings ->
                    endings.endOnRefusal("ABC-42", ReviewSweepService.SweepResult.Kind.GONE, "")));
  }
}
