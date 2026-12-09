package dev.jagt.orchestrator.job.deploy;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.DeployConfig;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import tools.jackson.databind.json.JsonMapper;

class DeployOnApprovalJobTest {

  private final ConfigService config = Mockito.mock(ConfigService.class);
  private final CommandService commands = Mockito.mock(CommandService.class);
  @TempDir private Path root;
  private StateService state;
  private DeployOnApprovalJob job;
  private final TaskState approved =
      TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED)
          .checks(cb -> cb.pipelineStatus("success"))
          .build();

  @BeforeEach
  void setUp() {
    OrchestratorProperties properties =
        OrchestratorProperties.defaults()
            .withRoot(root.toString())
            .withStateFile(root.resolve("state.json").toString());
    state =
        new StateService(
            new JsonMapper(),
            new OrchestratorPaths(properties, FakeHost.machine()).layout(),
            new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}),
            _ -> {});
    job = new DeployOnApprovalJob(config, commands, state);
  }

  @Test
  void deploysApprovedTaskNamingTheCodeHostAsWhoActed() {
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ConfigFile.Reviewing(null, null, null, new DeployConfig(true, null))));
    state.putTask("ABC-1", approved);
    ActionOrigin[] actedAs = new ActionOrigin[1];
    Mockito.when(commands.execute("ABC-1", TaskAction.DEPLOY))
        .thenAnswer(_ -> {
          actedAs[0] = OriginContext.current();
          return "deployed";
        });

    job.runOn(Map.of("ABC-1", approved));

    assertThat(actedAs[0]).isEqualTo(ActionOrigin.CODE_HOST);
  }

  @Test
  void leavesApprovedTaskToTheHumanWhileChecksNobodyRanStand() {
    TaskState unverified =
        TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED)
            .checks(cb -> cb.pipelineStatus("none").unverified(List.of("lint")))
            .build();
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ConfigFile.Reviewing(null, null, null, new DeployConfig(true, null))));
    state.putTask("ABC-1", unverified);

    job.runOn(Map.of("ABC-1", unverified));

    Mockito.verify(commands, Mockito.never())
        .execute(ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  @Test
  void leavesApprovedTaskToTheHumanWhenOnApprovalIsOff() {
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ConfigFile.Reviewing(null, null, null, new DeployConfig(false, null))));
    state.putTask("ABC-1", approved);

    job.runOn(Map.of("ABC-1", approved));

    Mockito.verify(commands, Mockito.never())
        .execute(ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  @Test
  void leavesApprovedTaskToTheHumanWhenOnApprovalIsUnset() {
    Mockito.when(config.load()).thenReturn(ConfigFile.defaults());
    state.putTask("ABC-1", approved);

    job.runOn(Map.of("ABC-1", approved));

    Mockito.verify(commands, Mockito.never())
        .execute(ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  @Test
  void doesNothingWhenTheMasterOrTheHumanDeployedFirst() {
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ConfigFile.Reviewing(null, null, null, new DeployConfig(true, null))));
    state.putTask("ABC-1", TaskStateBuilder.of("demo", "/wt", TaskStatus.DEPLOYED).build());

    job.runOn(Map.of("ABC-1", approved));

    Mockito.verify(commands, Mockito.never())
        .execute(ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  @Test
  void leavesTaskNotYetApprovedAlone() {
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ConfigFile.Reviewing(null, null, null, new DeployConfig(true, null))));
    TaskState reviewed = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build();

    job.runOn(Map.of("ABC-1", reviewed));

    Mockito.verify(commands, Mockito.never())
        .execute(ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  @Test
  void deploysApprovedRequestWhoseHostListsNoPipeline() {
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ConfigFile.Reviewing(null, null, null, new DeployConfig(true, null))));
    TaskState bare =
        TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED)
            .checks(cb -> cb.pipelineStatus("none"))
            .build();
    state.putTask("ABC-1", bare);

    job.runOn(Map.of("ABC-1", bare));

    Mockito.verify(commands, Mockito.times(1)).execute("ABC-1", TaskAction.DEPLOY);
  }

  @Test
  void leavesApprovedTaskAloneWhileItsChecksRun() {
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ConfigFile.Reviewing(null, null, null, new DeployConfig(true, null))));
    TaskState running =
        TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED)
            .checks(cb -> cb.pipelineStatus("running"))
            .build();
    state.putTask("ABC-1", running);

    job.runOn(Map.of("ABC-1", running));

    Mockito.verify(commands, Mockito.never())
        .execute(ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  @Nested
  class OneArrival {

    @Test
    void deploysOnceForOneArrivalAtApproved() {
      Mockito.when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withReviewing(
                      new ConfigFile.Reviewing(null, null, null, new DeployConfig(true, null))));
      state.putTask("ABC-1", approved);

      job.runOn(Map.of("ABC-1", approved));
      job.runOn(Map.of("ABC-1", approved));

      Mockito.verify(commands, Mockito.times(1)).execute("ABC-1", TaskAction.DEPLOY);
    }

    @Test
    void warnsOnceWhenTheDeployIsRefused() {
      Mockito.when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withReviewing(
                      new ConfigFile.Reviewing(null, null, null, new DeployConfig(true, null))));
      state.putTask("ABC-1", approved);
      Mockito.when(commands.execute("ABC-1", TaskAction.DEPLOY))
          .thenThrow(new IllegalStateException("checks are not green"));

      try (FakeLogCapture log = new FakeLogCapture(DeployOnApprovalJob.class)) {
        job.runOn(Map.of("ABC-1", approved));
        job.runOn(Map.of("ABC-1", approved));

        assertThat(log.events())
            .singleElement()
            .satisfies(event -> {
              assertThat(event.getLevel()).isEqualTo(Level.WARN);
              assertThat(event.getMessage()).isEqualTo("deploy on approval refused");
            });
      }
    }

    @Test
    void doesNotPressAgainForTheSameArrivalWhenJagtRestarts() {
      Mockito.when(config.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withReviewing(
                      new ConfigFile.Reviewing(null, null, null, new DeployConfig(true, null))));
      state.putTask("ABC-1", approved);
      job.runOn(Map.of("ABC-1", approved));

      new DeployOnApprovalJob(config, commands, state).runOn(Map.of("ABC-1", approved));

      Mockito.verify(commands, Mockito.times(1)).execute("ABC-1", TaskAction.DEPLOY);
    }
  }
}
