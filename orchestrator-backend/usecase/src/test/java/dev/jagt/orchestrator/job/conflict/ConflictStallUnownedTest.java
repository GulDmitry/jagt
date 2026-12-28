package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestConflictedTaskBuilder.conflictedTask;
import static dev.jagt.orchestrator.job.TestWaitingConflictBuilder.waitingConflict;
import static dev.jagt.orchestrator.job.conflict.TestConflictStallBuilder.conflictStall;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.deploy.DeployConflicts;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConflictStallUnownedTest {

  @TempDir private Path root;

  @Tag("scenario:task-flow/a-stall-nobody-settles")
  @ParameterizedTest
  @CsvSource({"deploy, UNOWNED", "answer, none"})
  void secondStallStopsTheTaskUnownedUnlessMineKeepsAnswer(String kept, String expected) {
    ConfigService config = mock(ConfigService.class);
    Clock clock = mock(Clock.class);
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", conflictedTask().build());
    ConflictStall stall = conflictStall().build(state, config, clock, mock(DowntimeRecord.class));
    DeployConflicts.WaitingConflict conflict = waitingConflict().build();
    when(config.load())
        .thenReturn(
            conflictStall()
                .config()
                .withArbiter(new ConfigFile.ArbiterConfig("act", null, null, List.of(kept), null)));
    when(clock.millis()).thenReturn(1_000L, 1_201_000L, 2_401_000L);

    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);

    Optional<TaskStop> stop =
        Optional.ofNullable(state.task("ABC-42").orElseThrow().standing().pendingStop());
    assertThat(stop.map(owed -> owed.trigger().name()).orElse("none")).isEqualTo(expected);
  }
}
