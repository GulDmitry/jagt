package dev.jagt.orchestrator.job.master;

import static dev.jagt.orchestrator.job.master.TestMasterDeployJobBuilder.masterDeployJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

class MasterDeployJobTest {

  private final StateService state = mock(StateService.class);
  private final ConfigService config = mock(ConfigService.class);
  private final MasterPress press = mock(MasterPress.class);

  static Stream<Arguments> pressCases() {
    return Stream.of(
        arguments(
            "reviewed task where deploy is not kept by the human",
            masterDeployJob().withMine(List.of("revert")),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED)
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("success").build()),
            List.of(TaskAction.DEPLOY)),
        arguments(
            "reviewed task whose checks run again",
            masterDeployJob().withMine(List.of("revert")),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED)
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("running").build()),
            List.of()),
        arguments(
            "task approved on the host before the job looked at it",
            masterDeployJob(),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED)
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("success").build()),
            List.of(TaskAction.DEPLOY)),
        arguments(
            "task where the master left an earlier step to the human",
            masterDeployJob(),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED)
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("success").build())
                .withWork(w -> w.withMaster(Master.defaults().withLeft("ship src/Login.java"))),
            List.of(TaskAction.DEPLOY)),
        arguments(
            "reviewed task where the host's approval is required",
            masterDeployJob().withRequireApproval(true),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build(),
            List.of()),
        arguments(
            "approved task where the host's approval is required",
            masterDeployJob().withRequireApproval(true),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED)
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("success").build()),
            List.of(TaskAction.DEPLOY)),
        arguments(
            "approved task whose open requests name no deploy branch",
            masterDeployJob().withUndeployable(true),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED)
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("success").build()),
            List.of()),
        arguments(
            "deploy the human kept",
            masterDeployJob().withMine(List.of("deploy")),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build(),
            List.of()),
        arguments(
            "deploy no step was named as the human's, which the human keeps by default",
            masterDeployJob().withMine(null),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build(),
            List.of()),
        arguments(
            "approved task whose blocked check no pipeline covers",
            masterDeployJob(),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED)
                .build()
                .withChecks(
                    c -> c.toBuilder().pipelineStatus("none").unverified(List.of("lint")).build()),
            List.of()),
        arguments(
            "approved task whose blocked check a green pipeline covers",
            masterDeployJob(),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.APPROVED)
                .build()
                .withChecks(c ->
                    c.toBuilder().pipelineStatus("success").unverified(List.of("lint")).build()),
            List.of(TaskAction.DEPLOY)),
        arguments(
            "request still open to review",
            masterDeployJob(),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.CI_POLLING).build(),
            List.of()),
        arguments(
            "master that only judges",
            masterDeployJob().withMode("judge"),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED).build(),
            List.of()),
        arguments(
            "revert the human kept on a deployed task",
            masterDeployJob().withMine(List.of("revert")),
            TaskStateBuilder.of("demo", "/wt", TaskStatus.DEPLOYED).build(),
            List.of()));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("pressCases")
  void pressesExactlyTheActionsTheCaseAllows(
      String situation,
      TestMasterDeployJobBuilder builder,
      TaskState task,
      List<TaskAction> expected) {
    when(config.load()).thenReturn(builder.config());
    Map<String, TaskState> tasks = Map.of("ABC-1", task);
    when(state.tasks()).thenReturn(tasks);

    builder.build(config, press, state, new FakeClock()).runOn(tasks);

    ArgumentCaptor<TaskAction> actions = ArgumentCaptor.captor();
    verify(press, times(expected.size())).press(anyString(), any(), actions.capture());
    assertThat(actions.getAllValues()).isEqualTo(expected);
  }

  @Test
  void pressesDeployOnceForAnArrivalThoughJagtRestarts(@TempDir Path root) {
    stateService()
        .withRoot(root)
        .build()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED)
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));
    when(config.load()).thenReturn(masterDeployJob().config());
    StateService before = stateService().withRoot(root).build();
    masterDeployJob().build(config, press, before, new FakeClock()).runOn(before.tasks());
    StateService restarted = stateService().withRoot(root).build();

    masterDeployJob().build(config, press, restarted, new FakeClock()).runOn(restarted.tasks());

    verify(press, times(1)).press(eq("ABC-1"), any(), eq(TaskAction.DEPLOY));
  }
}
