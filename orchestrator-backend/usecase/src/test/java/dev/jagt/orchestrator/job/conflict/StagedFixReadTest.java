package dev.jagt.orchestrator.job.conflict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.job.deploy.DeployConflicts;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.ArbiterConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StagedFixReadTest {

  private final ConfigService config = mock(ConfigService.class);
  private final DeployConflicts conflicts = mock(DeployConflicts.class);
  private final ConflictHandOff handOff = mock(ConflictHandOff.class);

  @Test
  void handsTheWaitingConflictOnWhereTheMasterActs() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT).build();
    DeployConflicts.WaitingConflict conflict =
        new DeployConflicts.WaitingConflict(
            Path.of("/src/ABC-42-deploy"),
            false,
            new Conflict.Progress(7, 0, "d"),
            null,
            false,
            SessionStanding.ABSENT);
    when(config.load())
        .thenReturn(ConfigFile.defaults().withArbiter(ArbiterConfig.defaults().withMode("act")));
    when(conflicts.waiting("ABC-42", task)).thenReturn(Optional.of(conflict));

    ConflictRead.Result result = new StagedFixRead(config, conflicts, handOff).read("ABC-42", task);

    verify(handOff).handle("ABC-42", conflict);
    assertThat(result.changed()).isTrue();
  }

  @Test
  void changesNothingWhereNoWorktreeHoldsTheConflict() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT).build();
    when(config.load())
        .thenReturn(ConfigFile.defaults().withArbiter(ArbiterConfig.defaults().withMode("act")));
    when(conflicts.waiting("ABC-42", task)).thenReturn(Optional.empty());

    ConflictRead.Result result = new StagedFixRead(config, conflicts, handOff).read("ABC-42", task);

    assertThat(result.changed()).isFalse();
  }

  @Test
  void leavesTheConflictToTheHumanWhereTheMasterOnlyJudges() {
    when(config.load())
        .thenReturn(ConfigFile.defaults().withArbiter(ArbiterConfig.defaults().withMode("judge")));

    ConflictRead.Result result =
        new StagedFixRead(config, conflicts, handOff)
            .read("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT).build());

    verifyNoInteractions(conflicts, handOff);
    assertThat(result.changed()).isFalse();
  }
}
