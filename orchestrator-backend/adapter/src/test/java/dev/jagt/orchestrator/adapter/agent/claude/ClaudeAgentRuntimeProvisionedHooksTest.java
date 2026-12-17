package dev.jagt.orchestrator.adapter.agent.claude;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeAgentRuntimeProvisionedHooksTest {

  @TempDir private Path root;

  private ProvisionedWorktreeModel world;

  @BeforeEach
  void provision() {
    world = ProvisionedWorktreeModel.in(root);
  }

  @Test
  void writesDeclaredEventAsHookThatReportsTheStateItMeans() throws Exception {
    String command =
        world
            .settings()
            .path("hooks")
            .path("SessionEnd")
            .path(0)
            .path("hooks")
            .path(0)
            .path("command")
            .asString("");
    assertThat(command).contains("/api/agent/session/gone", world.worktree().toString());
  }

  @Test
  void asksJagtAtTheEndOfEveryTurnWhetherTheTurnMayEnd() throws Exception {
    String command =
        world
            .settings()
            .path("hooks")
            .path("Stop")
            .path(0)
            .path("hooks")
            .path(0)
            .path("command")
            .asString("");
    assertThat(command).contains("/api/agent/session/turn-end", world.worktree().toString());
  }

  @Test
  void reportsTurnEndedOnAnApiErrorThroughItsOwnUnmatchedEvent() throws Exception {
    var hook = world.settings().path("hooks").path("StopFailure").path(0);
    assertThat(hook.has("matcher")).isFalse();
    assertThat(hook.path("hooks").path(0).path("command").asString(""))
        .contains("/api/agent/session/turn-failure", world.worktree().toString());
  }

  @Test
  void reportsPermissionPromptThroughItsOwnEventToTheEndpointAnsweringNothing() throws Exception {
    var hook = world.settings().path("hooks").path("PermissionRequest").path(0);
    assertThat(hook.has("matcher")).isFalse();
    assertThat(hook.path("hooks").path(0).path("command").asString(""))
        .contains("/api/agent/session/permission", world.worktree().toString());
  }

  @Test
  void writesTheGateAsHookOnTheShellAndTheFileWritingTools() throws Exception {
    var gate = world.settings().path("hooks").path("PreToolUse").path(0);
    assertThat(gate.path("matcher").asString(""))
        .isEqualTo("Bash|Edit|Write|MultiEdit|NotebookEdit");
    assertThat(gate.path("hooks").path(0).path("command").asString(""))
        .contains("/api/agent/tool", world.worktree().toString());
  }

  @Test
  void asksJagtBeforeTypedPromptReachesTheModelAndWaitsLongerForTheAnswer() throws Exception {
    var hook = world.settings().path("hooks").path("UserPromptSubmit");
    assertThat(hook).hasSize(1);
    assertThat(hook.path(0).path("hooks").path(0).path("command").asString(""))
        .contains("/api/agent/session/prompt", "-m 10", world.worktree().toString());
    assertThat(hook.path(0).path("hooks").path(0).path("timeout").asInt()).isEqualTo(15);
  }
}
