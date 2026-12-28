package dev.jagt.orchestrator.job.reconcile;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.review.DeployConfig;
import dev.jagt.orchestrator.config.review.ReviewingConfig;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.job.deploy.DeployPress;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

class DeployEffectApprovalTest {

  @TempDir private Path root;

  private final ConfigService config = Mockito.mock(ConfigService.class);
  private final CommandService commands = Mockito.mock(CommandService.class);
  private final CodeHost codeHost = Mockito.mock(CodeHost.class);
  private final FakeClock clock = new FakeClock();

  @Test
  void anApprovedRequestDeploysItselfOnceNamingTheCodeHostAsWhoActed() {
    StateService state = stateService().withRoot(root).build();
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ReviewingConfig(null, null, null, new DeployConfig(true, null))));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));
    ActionOrigin[] actedAs = new ActionOrigin[1];
    Mockito.when(commands.execute("ABC-42", TaskAction.DEPLOY))
        .thenAnswer(_ -> {
          actedAs[0] = OriginContext.current();
          return "deployed";
        });
    DeployEffect effect =
        new DeployEffect(codeHost, state, clock, new DeployPress(config, commands, state));

    effect.settled("ABC-42");
    effect.settled("ABC-42");

    Mockito.verify(commands, Mockito.times(1)).execute("ABC-42", TaskAction.DEPLOY);
    assertThat(actedAs[0]).isEqualTo(ActionOrigin.CODE_HOST);
  }

  @Test
  void anApprovedRequestIsLeftToTheHumanWhenDeployOnApprovalIsOff() {
    StateService state = stateService().withRoot(root).build();
    Mockito.when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withReviewing(
                    new ReviewingConfig(null, null, null, new DeployConfig(false, null))));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("success").build()));
    DeployEffect effect =
        new DeployEffect(codeHost, state, clock, new DeployPress(config, commands, state));

    effect.settled("ABC-42");

    Mockito.verifyNoInteractions(commands);
  }
}
