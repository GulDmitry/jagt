package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestConflictedTaskBuilder.conflictedTask;
import static dev.jagt.orchestrator.job.TestWaitingConflictBuilder.waitingConflict;
import static dev.jagt.orchestrator.job.conflict.TestConflictStallBuilder.conflictStall;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.deploy.DeployConflicts;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConflictStallDowntimeTest {

  @Test
  void leavesTheTimeJagtWasDownOutOfTheStall(@TempDir Path root) {
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(conflictStall().config());
    Clock clock = mock(Clock.class);
    when(clock.millis()).thenReturn(1_000L, 1_201_000L);
    DowntimeRecord downtimes = mock(DowntimeRecord.class);
    when(downtimes.overlap(anyLong(), eq(1_201_000L))).thenReturn(600_000L);
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", conflictedTask().build());
    DeployConflicts.WaitingConflict conflict = waitingConflict().build();
    ConflictStall stall = conflictStall().build(state, config, clock, downtimes);

    stall.watch("ABC-42", conflict);
    stall.watch("ABC-42", conflict);

    TaskState slept = state.task("ABC-42").orElseThrow();
    assertThat(slept.work().currentConflict(slept.standing()))
        .hasValueSatisfying(watch -> assertThat(watch.told()).isNull());
  }
}
