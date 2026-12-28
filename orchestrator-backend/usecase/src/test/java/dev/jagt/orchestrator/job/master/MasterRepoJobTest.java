package dev.jagt.orchestrator.job.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterRepoJobTest {

  private final StateService state = mock(StateService.class);
  private final ConfigService config = mock(ConfigService.class);
  private final MasterPress press = mock(MasterPress.class);
  private final MasterRepoJob job = new MasterRepoJob(state, config, press, new TurnMarks(state));
  private final ConfigFile.ArbiterConfig acting =
      new ConfigFile.ArbiterConfig(
          "act", null, null, List.of("scope", "plan", "replan", "deploy", "revert"), null);
  private final TaskState asking =
      TaskStateBuilder.of("demo", "/wt", TaskStatus.IN_PROGRESS)
          .standing(sb -> sb.message("needs the registry").report(AgentReport.QUESTION))
          .work(wb -> wb.repoRequest("registry"))
          .build();

  @Test
  void attachesTheRepositorySessionAskedForWhereTheMasterHoldsTheRight() {
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(acting));
    when(state.tasks()).thenReturn(Map.of("ABC-1", asking));

    job.run();

    verify(press).execute("ABC-1", TaskAction.ADD_REPO);
  }

  @Test
  void leavesTheRepositoryToTheHumanWhoKeptIt() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(
                    new ConfigFile.ArbiterConfig("act", null, null, List.of("repo"), null)));
    when(state.tasks()).thenReturn(Map.of("ABC-1", asking));

    job.run();

    verify(press, never()).execute(anyString(), any());
  }

  @Test
  void attachesNothingWhereTheMasterOnlyJudges() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, null, null)));
    when(state.tasks()).thenReturn(Map.of("ABC-1", asking));

    job.run();

    verify(press, never()).execute(anyString(), any());
  }

  @Test
  void attachesNothingForTaskThatAskedForNoRepository() {
    when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(acting));
    when(state.tasks())
        .thenReturn(
            Map.of(
                "ABC-1",
                TaskStateBuilder.of("demo", "/wt", TaskStatus.IN_PROGRESS)
                    .standing(sb -> sb.message("which rule?").report(AgentReport.QUESTION))
                    .build()));

    job.run();

    verify(press, never()).execute(anyString(), any());
  }

  @Nested
  class WhereTheStateLivesOnDisk {

    @TempDir private Path root;

    @BeforeEach
    void theRequestIsOnTheDiskAndTheMasterActs() {
      stateService().withRoot(root).build().putTask("ABC-1", asking);
      when(config.load()).thenReturn(ConfigFile.defaults().withArbiter(acting));
    }

    @Test
    void pressesOnceWhileTheSameRequestStandsThoughJagtRestarts() {
      StateService before = stateService().withRoot(root).build();
      new MasterRepoJob(before, config, press, new TurnMarks(before)).run();
      StateService restarted = stateService().withRoot(root).build();

      new MasterRepoJob(restarted, config, press, new TurnMarks(restarted)).run();

      verify(press, times(1)).execute("ABC-1", TaskAction.ADD_REPO);
    }

    @Test
    void pressesAgainWhenTheSameProjectIsAskedForAfterTheFirstRequestEnded() {
      StateService tasks = stateService().withRoot(root).build();
      MasterRepoJob onDisk = new MasterRepoJob(tasks, config, press, new TurnMarks(tasks));

      onDisk.run();
      tasks.updateTask("ABC-1", task -> task.withWork(w -> w.withRepoRequest(null)));
      onDisk.run();
      tasks.updateTask("ABC-1", task -> task.withWork(w -> w.withRepoRequest("registry")));
      onDisk.run();

      verify(press, times(2)).execute("ABC-1", TaskAction.ADD_REPO);
    }
  }
}
