package dev.jagt.orchestrator.port.agent.role;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class AgentLaunchTest {

  private final AgentLaunch launch =
      (worktree, mode) -> "run in " + worktree + (mode == LaunchMode.PLAN ? " planning" : "");

  @Test
  void startsTheSameSessionWhateverModelOrPromptRuntimeCannotBeTold() {
    assertThat(launch.launchCommand(Path.of("/wt"), LaunchMode.PLAN, "fast"))
        .isEqualTo("run in /wt planning");
    assertThat(launch.launchCommand(Path.of("/wt"), LaunchMode.WORK, "fast", "a brief"))
        .isEqualTo("run in /wt");
  }

  @Test
  void hasNoShellEscapeWhereTheRuntimeNamesNone() {
    assertThat(launch.shellEscape()).isEmpty();
  }

  @Test
  void revivesSessionByStartingFreshOneWhereTheRuntimeKeepsNothingToReEnter() {
    assertThat(launch.reviveCommand(Path.of("/wt"))).isEqualTo("run in /wt");
  }

  @Test
  void startsWorkspaceSessionAsPlainOneWhereTheRuntimeCannotBeTold() {
    assertThat(
            launch.workspaceCommand(
                Path.of("/ws"),
                "fast",
                "a brief",
                new CheckerReader.Workspace(Path.of("/ws"), List.of())))
        .isEqualTo("run in /ws");
  }

  @Test
  void startsSessionOnTheRungModelWhereOneIsNamedAndOnTheCliDefaultWhereNot() {
    AgentLaunch modelAware =
        new AgentLaunch() {
          @Override
          public String launchCommand(Path worktree, LaunchMode mode) {
            return "run";
          }

          @Override
          public String launchCommand(Path worktree, LaunchMode mode, String model) {
            return "run " + model;
          }
        };

    assertThat(modelAware.sessionCommand(Path.of("/wt"), LaunchMode.WORK, new Rung("", "opus", "")))
        .isEqualTo("run opus");
    assertThat(modelAware.sessionCommand(Path.of("/wt"), LaunchMode.WORK, new Rung("", "", "")))
        .isEqualTo("run");
  }
}
