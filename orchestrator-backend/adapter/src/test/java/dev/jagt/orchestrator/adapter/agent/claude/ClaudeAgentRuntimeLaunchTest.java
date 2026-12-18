package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeAgentRuntimeLaunchTest {

  @Test
  void answersTheCliNameClaude() {
    assertThat(claudeRuntime().build(new FakeClock()).runtime().cli()).isEqualTo("claude");
  }

  @Test
  void launchesTheClaudeCliWithTheBootstrapPromptQuoted(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md"), "## start\n\nRead AGENTS.md and work\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(runtime.launch().launchCommand(Path.of("/wt"), LaunchMode.WORK))
        .isEqualTo("CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude 'Read AGENTS.md and work'");
  }

  @Test
  void startsNoCliPlanModeWhenThePlanIsAskedFirstBecauseTheBoardApprovesIt(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## start\n\ngo\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(runtime.launch().launchCommand(Path.of("/wt"), LaunchMode.PLAN))
        .isEqualTo("CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude 'go'");
  }

  @Test
  void keepsPromptWithAnApostropheOneShellArgumentInsteadOfBreakingTheLaunch(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## start\n\nit's fine\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(runtime.launch().launchCommand(Path.of("/wt"), LaunchMode.WORK))
        .isEqualTo("CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude 'it'\\''s fine'");
  }

  @Test
  void pinsTheModelAskedForAsOneShellArgument(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## start\n\nwork\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(runtime.launch().launchCommand(Path.of("/wt"), LaunchMode.PLAN, " opus "))
        .isEqualTo("CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude --model 'opus' 'work'");
  }

  @Test
  void launchesTheSessionOnTheModelAndEffortOfItsRung(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## start\n\nwork\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(
            runtime
                .launch()
                .sessionCommand(
                    Path.of("/wt"), LaunchMode.WORK, new Rung("claude", "sonnet", "medium")))
        .isEqualTo(
            "CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude --model 'sonnet' --effort 'medium'"
                + " 'work'");
  }

  @Test
  void leavesModelAndEffortToTheCliWhenTheRungNamesNone(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## start\n\nbegin\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(runtime.launch().sessionCommand(Path.of("/wt"), LaunchMode.WORK, Rung.none()))
        .isEqualTo("CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude 'begin'");
  }

  @Test
  void leavesTheModelToTheCliWhenNoneIsAskedFor(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## start\n\nbegin\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(runtime.launch().launchCommand(Path.of("/wt"), LaunchMode.WORK, "  "))
        .isEqualTo("CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude 'begin'");
  }

  @Test
  void fallsBackToTheCliNameWhereTheConfiguredCommandIsBlank() {
    assertThat(new ClaudeProperties("  ", "", "", List.of()).command()).isEqualTo("claude");
  }

  @Test
  void keepsConfiguredCommand() {
    assertThat(new ClaudeProperties("/opt/bin/claude", "", "", List.of()).command())
        .isEqualTo("/opt/bin/claude");
  }

  @Test
  void namesItselfAndTheModelsItOffersAndReadsWhatTheHumanTyped() {
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.runtime().displayName()).isEqualTo("Claude");
    assertThat(runtime.runtime().models()).containsExactly("fable", "opus", "sonnet", "haiku");
    assertThat(runtime.runtime().tiers())
        .containsExactly(
            new Rung("claude", "sonnet", "medium"),
            new Rung("claude", "sonnet", "high"),
            new Rung("claude", "opus", "high"));
    assertThat(runtime.runtime().efforts())
        .containsExactly("low", "medium", "high", "xhigh", "max");
    assertThat(runtime.transcript().readsWhatTheHumanTyped()).isTrue();
  }
}
