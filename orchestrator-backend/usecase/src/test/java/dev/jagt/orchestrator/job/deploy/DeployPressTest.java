package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.DeployConfig;
import dev.jagt.orchestrator.config.review.ReviewingConfig;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DeployPressTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final CommandService commands = mock(CommandService.class);
  private final Deployment.Target open = Deployment.Target.of("proj", "dev");
  private StateService state;
  private DeployPress press;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ReviewingConfig(null, null, null, new DeployConfig(true, null))));
    press = new DeployPress(config, commands, state);
  }

  @Test
  void requestApprovedWhileTheTaskIsNotApprovedPressesNothing() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));

    press.onApproval("ABC-42");

    verify(commands, never()).execute("ABC-42", TaskAction.DEPLOY);
  }

  @Test
  void approvedTaskWithUnverifiedChecksAndNoGreenPipelineIsNotPressed() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .build()
            .withChecks(
                c -> c.toBuilder().pipelineStatus("none").unverified(List.of("lint")).build()));

    press.onApproval("ABC-42");

    verify(commands, never()).execute("ABC-42", TaskAction.DEPLOY);
  }

  @Test
  void taskApprovedAgainAfterLeavingApprovalIsPressedAgain() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));
    press.onApproval("ABC-42");
    state.updateTask("ABC-42", live -> live.withStatus(TaskStatus.IN_PROGRESS, null, 6_000));
    state.updateTask("ABC-42", live -> live.withStatus(TaskStatus.APPROVED, null, 9_000));

    press.onApproval("ABC-42");

    verify(commands, times(2)).execute("ABC-42", TaskAction.DEPLOY);
  }

  @Test
  void refusedPressOnApprovalIsLoggedAtWarnWithItsOwnEvent() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));
    when(commands.execute("ABC-42", TaskAction.DEPLOY))
        .thenThrow(new IllegalStateException("no commit beyond dev"));

    try (FakeLogCapture log = new FakeLogCapture(DeployPress.class)) {
      press.onApproval("ABC-42");

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel().toString()).isEqualTo("WARN");
            assertThat(event.getFormattedMessage()).isEqualTo("deploy on approval refused");
          });
    }
  }

  @Test
  void deployWhoseTargetsAllLandedIsNotFinished() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED).build());
    DeployStep.Opened landed = new DeployStep.Opened(List.of(open.withMerge("abc1234")));
    state.reduce(
        "ABC-42", (reducer, task) -> reducer.deploys().deployStepped(task, landed, 1_000L));

    press.finish("ABC-42");

    verify(commands, never()).execute("ABC-42", TaskAction.DEPLOY);
  }

  @Test
  void taskWithNoDeploymentIsNotFinished() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED).build());

    press.finish("ABC-42");

    verify(commands, never()).execute("ABC-42", TaskAction.DEPLOY);
  }

  @Test
  void refusedFinishIsLoggedAtWarnWithItsOwnEvent() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED).build());
    DeployStep.Opened unlanded = new DeployStep.Opened(List.of(open));
    state.reduce(
        "ABC-42", (reducer, task) -> reducer.deploys().deployStepped(task, unlanded, 1_000L));
    when(commands.execute("ABC-42", TaskAction.DEPLOY))
        .thenThrow(new IllegalStateException("no commit beyond dev"));

    try (FakeLogCapture log = new FakeLogCapture(DeployPress.class)) {
      press.finish("ABC-42");

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel().toString()).isEqualTo("WARN");
            assertThat(event.getFormattedMessage()).isEqualTo("deploy finish refused");
          });
    }
  }
}
