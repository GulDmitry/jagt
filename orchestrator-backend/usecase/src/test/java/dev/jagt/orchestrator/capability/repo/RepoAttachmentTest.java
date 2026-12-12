package dev.jagt.orchestrator.capability.repo;

import static dev.jagt.orchestrator.capability.repo.TestRegistryRequestTaskBuilder.registryRequestTask;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RepoAttach;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoAttachmentTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final RepoAttach worktrees = mock(RepoAttach.class);
  private final StepRelay relay = mock(StepRelay.class);
  private StateService state;
  private RepoAttachment attachment;

  private final NewRepo registry =
      new NewRepo(
          "registry",
          new ProjectConfig("/reg", "origin/main", null, java.util.List.of()),
          Path.of("/reg"),
          Path.of("/wt/ABC-7-registry"),
          Path.of("/reg/.git"),
          "origin/main",
          "url",
          false);

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(root).build();
    attachment = new RepoAttachment(config, state, worktrees, relay);
    when(config.load()).thenReturn(ConfigFile.defaults());
  }

  @Test
  void tellsTheSessionWhereTheRepositoryItAskedForNowIs() {
    state.putTask("ABC-7", registryRequestTask().build());
    when(worktrees.attach(eq("ABC-7"), eq("registry"), any())).thenReturn(registry);

    String said = attachment.attach("ABC-7");

    verify(relay)
        .relay(
            eq("ABC-7"),
            eq(Step.REPO),
            contains("/wt/ABC-7-registry"),
            eq(StepRelay.Delivery.UNDER),
            any(SessionStanding.class));
    assertThat(said).contains("the session was told");
  }

  @Test
  void saysSoWhenTheRepositoryIsAddedButTheSessionCouldNotBeTold() {
    state.putTask("ABC-7", registryRequestTask().build());
    when(worktrees.attach(eq("ABC-7"), eq("registry"), any())).thenReturn(registry);
    doThrow(new PortFailure("no window"))
        .when(relay)
        .relay(any(), any(), any(), eq(StepRelay.Delivery.UNDER), any(SessionStanding.class));

    String said = attachment.attach("ABC-7");

    assertThat(said)
        .contains("/wt/ABC-7-registry")
        .contains("could not be told")
        .contains("no window");
  }

  @Test
  void refusesTaskThatAskedForNoRepositoryWithoutCuttingAnything() {
    state.putTask("ABC-7", aliasedTask("api", "/wt/ABC-7-api", TaskStatus.IN_PROGRESS).build());

    assertThatThrownBy(() -> attachment.attach("ABC-7")).isInstanceOf(Refusal.class);

    verify(worktrees, never()).attach(any(), any(), any());
  }
}
