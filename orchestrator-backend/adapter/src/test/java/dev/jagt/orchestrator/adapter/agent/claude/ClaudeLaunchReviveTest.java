package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeLaunchReviveTest {

  @Test
  void continuesTheWorktreesNewestConversationWhenJagtReEntersSessionItDidNotEnd(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md"),
        "## start\n\ngo\n\n## revive\n\npick up where you left off\n");
    Path worktree = Files.createDirectories(root.resolve("wt"));
    Files.writeString(
        Files.createDirectories(
                ClaudeTranscripts.projectsDir(FakeHost.machine())
                    .resolve(ClaudeTranscripts.slug(worktree)))
            .resolve("s.jsonl"),
        "{}\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(runtime.launch().reviveCommand(worktree))
        .isEqualTo(
            "CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude --continue 'pick up where you left"
                + " off'");
  }

  @Test
  void startsAfreshWhenJagtRevivesWorktreeHoldingNoConversation(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/brief.md"),
        "## start\n\ngo\n\n## revive\n\npick up where you left off\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(runtime.launch().reviveCommand(root.resolve("wt")))
        .isEqualTo("CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude 'go'");
  }
}
