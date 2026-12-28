package dev.jagt.orchestrator.service.stop;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.StopDue;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskStopsTest {

  private final Clock clock = new FakeClock(Instant.ofEpochMilli(100_000_000));

  private final TaskState polling =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();

  @TempDir private Path root;

  private StateService state;
  private TaskStops stops;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    stops = taskStops().withRoot(root).build(state, clock);
  }

  @Nested
  class Evidence {

    @Test
    void keepsStopsEvidenceUpToTheCapAndFlagsTheCut() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());

      TaskStop stop =
          stops.stop("ABC-42", TaskStop.Trigger.ACCEPTANCE_FAILED, "x".repeat(5_000)).orElseThrow();

      assertThat(stop.evidence()).isEqualTo("x".repeat(4_000) + "\n[cut]");
    }

    @Test
    void keepsEvidenceWholeWhenItIsExactlyTheCap() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build());

      TaskStop stop =
          stops.stop("ABC-42", TaskStop.Trigger.ACCEPTANCE_FAILED, "x".repeat(4_000)).orElseThrow();

      assertThat(stop.evidence()).isEqualTo("x".repeat(4_000));
    }
  }

  @Nested
  class Ships {

    @Test
    void refusesTheFifthUnaskedShipWithinTheWindow() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
              .standing(sb ->
                  sb.history(
                      List.of(
                          new StatusChange(TaskStatus.SHIPPING, 99_000_000, ActionOrigin.MASTER),
                          new StatusChange(TaskStatus.SHIPPING, 99_200_000, ActionOrigin.MASTER),
                          new StatusChange(TaskStatus.SHIPPING, 99_400_000, ActionOrigin.MASTER),
                          new StatusChange(TaskStatus.SHIPPING, 99_600_000, ActionOrigin.MASTER),
                          new StatusChange(
                              TaskStatus.REVIEW_PENDING, 99_800_000, ActionOrigin.MCP))))
              .build());

      boolean may = stops.mayShip("ABC-42");

      assertThat(may).isFalse();
      assertThat(state.task("ABC-42").orElseThrow().work().stop())
          .extracting(TaskStop::trigger)
          .isEqualTo(TaskStop.Trigger.SHIPS);
    }

    @Test
    void countsShipsStopOnTheRequestOpenAndVerificationStopOnNone() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withRequests(r -> r.withMrUrl("https://host/mr/571", 1)));
      state.putTask(
          "ABC-43",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .build()
              .withRequests(r -> r.withMrUrl("https://host/mr/572", 1)));

      stops.stop("ABC-42", TaskStop.Trigger.SHIPS, "4 ships");
      stops.stop("ABC-43", TaskStop.Trigger.ROUNDS, "3 rounds");

      assertThat(Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().stop()).request())
          .isEqualTo("https://host/mr/571");
      assertThat(Objects.requireNonNull(state.task("ABC-43").orElseThrow().work().stop()).request())
          .isNull();
    }

    @Test
    void letsFreshTaskShip() {
      state.putTask(
          "ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build());

      assertThat(stops.mayShip("ABC-42")).isTrue();
      assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
    }

    @Test
    void stopsTaskWhoseUnattendedMovesFillTheHourBeforeRoundIsDue() {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .standing(sb ->
                  sb.history(
                      IntStream.range(0, 20)
                          .mapToObj(i ->
                              new StatusChange(
                                  TaskStatus.CI_POLLING, 99_000_000 + i, ActionOrigin.MASTER))
                          .toList()))
              .build());

      boolean due = stops.roundDue("ABC-42", "review");

      assertThat(due).isFalse();
      assertThat(state.task("ABC-42").orElseThrow().work().stop())
          .extracting(TaskStop::trigger)
          .isEqualTo(TaskStop.Trigger.PACE);
    }
  }

  @Nested
  class Standing {

    @Test
    void reportsTaskStoppedOnlyOnceStopStandsOnIt() {
      state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());
      state.putTask(
          "ABC-2",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.STALLED, 2, "3 rounds")))
              .build());

      assertThat(stops.stopped("ABC-1")).isFalse();
      assertThat(stops.stopped("ABC-2")).isTrue();
      assertThat(stops.stopped("ABC-9")).isFalse();
    }

    @Test
    void answersTripWithTheStopItWroteAndLaterWithTheOneStanding() {
      state.putTask("ABC-42", polling);
      StopDue due = new StopDue(TaskStop.Trigger.CHECKS, "3 reads could not list the checks");
      TaskStop first =
          new TaskStop(TaskStop.Trigger.CHECKS, 100_000_000, "3 reads could not list the checks");

      Optional<TaskStop> tripped = stops.trip("ABC-42", task -> task, _ -> Optional.of(due));
      Optional<TaskStop> standing = stops.trip("ABC-42", task -> task, _ -> Optional.empty());

      assertThat(tripped).contains(first);
      assertThat(standing).contains(first);
      assertThat(state.task("ABC-42").orElseThrow().work().stop()).isEqualTo(first);
    }

    @Test
    void answersWhetherStopOfTheTriggerStandsOnTheTask() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.INFRA, 2, "down")))
              .build());
      state.putTask("ABC-2", TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build());

      assertThat(stops.standing("ABC-1", TaskStop.Trigger.INFRA)).isTrue();
      assertThat(stops.standing("ABC-1", TaskStop.Trigger.CHECKS)).isFalse();
      assertThat(stops.standing("ABC-2", TaskStop.Trigger.INFRA)).isFalse();
      assertThat(stops.standing("ABC-9", TaskStop.Trigger.INFRA)).isFalse();
    }

    @Test
    void journalsStopOnceWhenItTrips() throws IOException {
      state.putTask(
          "ABC-42",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .ticket(tb -> tb.alias("cart"))
              .build());

      stops.stop("ABC-42", TaskStop.Trigger.CHECKS, "3 reads could not list the checks");
      stops.stop("ABC-42", TaskStop.Trigger.ROUNDS, "later");

      assertThat(Files.readAllLines(root.resolve("records/stops.jsonl")))
          .containsExactly(
              "{\"at\":100000000,\"task\":\"ABC-42\",\"alias\":\"cart\",\"trigger\":\"CHECKS\","
                  + "\"status\":\"CI_POLLING\",\"evidence\":\"3 reads could not list the checks\","
                  + "\"steps\":{\"history\":[{\"status\":\"CI_POLLING\",\"at\":0}],\"trail\":[]}}");
    }
  }

  @Nested
  class Pause {

    @Test
    void pausesStartedTaskOnTheHumansWordWithTheirReason() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());

      String answer = stops.pauseOnWord("ABC-42", "until the managers answer");

      assertThat(answer).startsWith("pause ABC-42: nothing of jagt moves it");
      assertThat(state.task("ABC-42").orElseThrow().work().stop())
          .extracting(TaskStop::trigger, TaskStop::evidence)
          .containsExactly(TaskStop.Trigger.PAUSE, "until the managers answer");
    }

    @Test
    void refusesPauseOnTheHumansWordWherePauseIsNotOffered() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.PLAN_PENDING).build());

      assertThatThrownBy(() -> stops.pauseOnWord("ABC-42", "until the managers answer"))
          .isInstanceOf(Refusal.class);
      assertThat(state.task("ABC-42").orElseThrow().work().stopped()).isFalse();
    }
  }
}
