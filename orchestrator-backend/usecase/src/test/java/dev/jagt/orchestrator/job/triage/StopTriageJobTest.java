package dev.jagt.orchestrator.job.triage;

import static dev.jagt.orchestrator.job.triage.TestStopTriageBuilder.stopTriage;
import static dev.jagt.orchestrator.job.triage.TestStopTriageJobBuilder.stopTriageJob;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.stubbing.Answer;

class StopTriageJobTest {

  @TempDir private Path root;
  private StopTriageWorldModel world;

  @BeforeEach
  void taskStoppedOnShipsWhereTriageIsOn() {
    world = StopTriageWorldModel.of(root);
  }

  static Stream<Arguments> triageReads() {
    return Stream.of(
        arguments(
            "read gains the triage line",
            (Answer<StopTriage>) _ -> stopTriage().build(),
            "triage reads: jagt — ships counted past a merge (H), lift looks safe"),
        arguments(
            "failed read says so and the stop is not asked again",
            (Answer<StopTriage>)
                _ -> {
                  throw new StopTriageFailed("git state changed");
                },
            "triage could not read: git state changed"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("triageReads")
  void stopIsReadOnceAndItsHoverSaysWhatTheReadWas(
      String situation, Answer<StopTriage> read, String line) {
    when(world.panel().read(anyString(), any(), any(), anyString())).thenAnswer(read);
    StopTriageJob job =
        stopTriageJob()
            .build(world.config(), world.panel(), world.state(), world.paths(), new FakeClock());

    job.runOn(world.state().tasks());
    job.runOn(world.state().tasks());

    verify(world.panel(), times(1)).read(anyString(), any(), any(), anyString());
    assertThat(
            Objects.requireNonNull(
                    Objects.requireNonNull(world.state().task("ABC-42").orElseThrow().work().stop())
                        .triage())
                .line())
        .isEqualTo(line);
  }

  @Test
  void nothingIsReadWhereTriageIsNotEnabled() {
    when(world.config().load()).thenReturn(stopTriageJob().withTriage(false).config());

    stopTriageJob()
        .build(world.config(), world.panel(), world.state(), world.paths(), new FakeClock())
        .runOn(world.state().tasks());

    verifyNoInteractions(world.panel());
    assertThat(
            Objects.requireNonNull(world.state().task("ABC-42").orElseThrow().work().stop())
                .triage())
        .isNull();
  }

  @Test
  void liftEndsTheReadAndTheNextStopIsReadAfresh() {
    StopTriageJob job =
        stopTriageJob()
            .build(world.config(), world.panel(), world.state(), world.paths(), new FakeClock());
    job.runOn(world.state().tasks());

    world.state().updateTask("ABC-42", task -> task.lifted(6));
    assertThat(world.state().task("ABC-42").orElseThrow().work().stop()).isNull();
    world
        .state()
        .updateTask(
            "ABC-42",
            task ->
                task.withWork(
                    w -> w.withStop(new TaskStop(TaskStop.Trigger.ROUNDS, 9, "4 rounds"))));
    job.runOn(world.state().tasks());

    verify(world.panel(), times(2)).read(anyString(), any(), any(), anyString());
    assertThat(
            Objects.requireNonNull(world.state().task("ABC-42").orElseThrow().work().stop())
                .triage())
        .isEqualTo(stopTriage().build());
  }
}
