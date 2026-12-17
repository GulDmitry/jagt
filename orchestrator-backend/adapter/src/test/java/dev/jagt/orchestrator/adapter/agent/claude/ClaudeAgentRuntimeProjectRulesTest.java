package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeAgentRuntimeProjectRulesTest {

  @TempDir private Path root;

  private Path worktree;
  private TestClaudeRuntimeBuilder.Driver runtime;
  private Path briefing;

  @BeforeEach
  void provision() throws Exception {
    worktree = root.resolve("ABC-1-proj");
    worktree.toFile().mkdirs();
    Files.writeString(worktree.resolve("CLAUDE.md"), "project rules");
    runtime = claudeRuntime().build(new FakeClock());
    briefing = runtime.files().systemKnowledgeFile(worktree);
    runtime.provisioning().provisionWorktree(AgentWorktree.of(worktree, root));
  }

  @Test
  void writesTheBriefingBesideTheRepositorysOwnClaudeMdInsteadOfReplacingIt() throws Exception {
    assertThat(briefing).isEqualTo(worktree.resolve("CLAUDE.local.md"));
    assertThat(Files.readString(worktree.resolve("CLAUDE.md"))).isEqualTo("project rules");
  }

  @Test
  void findsTheBriefingBesideTheRepositorysOwnClaudeMdOnceTheWorktreeIsProvisioned()
      throws Exception {
    Files.writeString(briefing, "the briefing");

    Path again = runtime.files().briefedFile(worktree);

    assertThat(again).isEqualTo(worktree.resolve("CLAUDE.local.md"));
  }
}
