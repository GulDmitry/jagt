package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeAgentRuntimePinnedServersTest {

  @Test
  void startsWithJagtsServerAndThePinnedOnesAloneWhenServersArePinned(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## start\n\ngo\n");
    var runtime =
        claudeRuntime()
            .withBriefRoot(root.toString())
            .withProperties(new ClaudeProperties("claude", "/stand/servers.json", "", List.of()))
            .build(new FakeClock());

    assertThat(runtime.launch().launchCommand(Path.of("/wt"), LaunchMode.WORK))
        .isEqualTo(
            "CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude --mcp-config '/wt/.mcp.json'"
                + " '/stand/servers.json' --strict-mcp-config 'go'");
  }

  @Test
  void revivesWithThePinnedServersAloneWhenServersArePinned(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## revive\n\ngo on\n");
    Path worktree = Files.createDirectories(root.resolve("wt"));
    Files.writeString(
        Files.createDirectories(
                ClaudeTranscripts.projectsDir(FakeHost.machine())
                    .resolve(ClaudeTranscripts.slug(worktree)))
            .resolve("s.jsonl"),
        "{}\n");
    var runtime =
        claudeRuntime()
            .withBriefRoot(root.toString())
            .withProperties(new ClaudeProperties("claude", "/stand/servers.json", "", List.of()))
            .build(new FakeClock());

    assertThat(runtime.launch().reviveCommand(worktree))
        .isEqualTo(
            "CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude --mcp-config '"
                + worktree.resolve(".mcp.json")
                + "' '/stand/servers.json' --strict-mcp-config --continue 'go on'");
  }
}
