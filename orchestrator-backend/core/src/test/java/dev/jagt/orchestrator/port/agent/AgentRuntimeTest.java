package dev.jagt.orchestrator.port.agent;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.CheckerReader;
import java.nio.file.Path;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class AgentRuntimeTest {

  @Test
  void startsTheSameSessionWhateverModelOrPromptRuntimeCannotBeTold() {
    AgentRuntime runtime = new Minimal();

    assertThat(runtime.launchCommand(Path.of("/wt"), LaunchMode.PLAN, "fast"))
        .isEqualTo("run in /wt planning");
    assertThat(runtime.launchCommand(Path.of("/wt"), LaunchMode.WORK, "fast", "a brief"))
        .isEqualTo("run in /wt");
  }

  @Test
  void hasNoShellEscapeWhereTheRuntimeNamesNone() {
    assertThat(new Minimal().shellEscape()).isEmpty();
  }

  @Test
  void revivesSessionByStartingFreshOneWhereTheRuntimeKeepsNothingToReEnter() {
    assertThat(new Minimal().reviveCommand(Path.of("/wt"))).isEqualTo("run in /wt");
  }

  @Test
  void startsWorkspaceSessionAsPlainOneWhereTheRuntimeCannotBeTold() {
    assertThat(
            new Minimal()
                .workspaceCommand(
                    Path.of("/ws"),
                    "fast",
                    "a brief",
                    new CheckerReader.Workspace(Path.of("/ws"), java.util.List.of())))
        .isEqualTo("run in /ws");
  }

  @Test
  void offersNoModelByDefault() {
    assertThat(new Minimal().models()).isEmpty();
  }

  @Test
  void leavesTheRepositorysAgentFileForTheNextTaskToReadByDefault() {
    assertThat(new Minimal().projectAgentFiles()).containsExactly("AGENTS.md");
  }

  @Test
  void readsNothingTheHumanTypedAndHoldsNoDraftWhereItCannot() {
    AgentRuntime runtime = new Minimal();

    assertThat(runtime.readsWhatTheHumanTyped()).isFalse();
    assertThat(runtime.humanSaid(Path.of("/wt"), java.util.Set.of())).isEmpty();
    assertThat(runtime.holdsDraft("> half a sent")).isFalse();
  }

  @Test
  void holdsNoPromptToBeTheHumansWhereItCannotReadTheRecord() {
    assertThat(new Minimal().humanExchangeOpen(Path.of("/wt"), java.util.Set.of())).isFalse();
  }

  private static final class Minimal implements AgentRuntime {

    @Override
    public String displayName() {
      return "minimal";
    }

    @Override
    public String launchCommand(Path worktree, LaunchMode mode) {
      return "run in " + worktree + (mode == LaunchMode.PLAN ? " planning" : "");
    }

    @Override
    public Path systemKnowledgeFile(Path worktree) {
      return worktree.resolve("AGENTS.md");
    }

    @Override
    public void provisionWorktree(AgentWorktree worktree) {}

    @Override
    public OptionalLong lastSessionActivity(Path worktree) {
      return OptionalLong.empty();
    }
  }
}
