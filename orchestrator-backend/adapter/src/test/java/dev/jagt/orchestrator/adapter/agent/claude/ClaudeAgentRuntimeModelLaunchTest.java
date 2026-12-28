package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeAgentRuntimeModelLaunchTest {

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
}
