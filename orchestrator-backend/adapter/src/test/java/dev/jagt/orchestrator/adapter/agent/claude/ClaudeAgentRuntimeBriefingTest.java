package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeAgentRuntimeBriefingTest {

  @Test
  void writesTheBriefingBesideTheRepositorysOwnAgentsMdInsteadOfReplacingIt(@TempDir Path root)
      throws Exception {
    Path worktree = root.resolve("ABC-1-proj");
    worktree.toFile().mkdirs();
    Files.writeString(worktree.resolve(AgentFiles.KNOWLEDGE_FILE), "project rules");

    var runtime = claudeRuntime().build(new FakeClock());
    Path briefing = runtime.files().systemKnowledgeFile(worktree);
    runtime.provisioning().provisionWorktree(AgentWorktree.of(worktree, root));

    assertThat(briefing).isEqualTo(worktree.resolve("CLAUDE.local.md"));
    assertThat(Files.readString(worktree.resolve(AgentFiles.KNOWLEDGE_FILE)))
        .isEqualTo("project rules");
  }

  @Test
  void findsTheBriefingAtTheRootNameOnceTheWorktreeIsProvisionedWhereTheRootWasFree(
      @TempDir Path root) throws Exception {
    Path worktree = root.resolve("ABC-1-proj");
    worktree.toFile().mkdirs();
    var runtime = claudeRuntime().build(new FakeClock());
    Path briefing = runtime.files().systemKnowledgeFile(worktree);
    runtime.provisioning().provisionWorktree(AgentWorktree.of(worktree, root));
    Files.writeString(briefing, "the briefing");

    Path again = runtime.files().briefedFile(worktree);

    assertThat(again).isEqualTo(worktree.resolve(AgentFiles.KNOWLEDGE_FILE));
  }

  @Test
  void refusesToStartAnAgentWhenTheRepositoryOwnsEveryNameTheBriefingCouldTake(@TempDir Path root)
      throws Exception {
    Path worktree = root.resolve("ABC-1-proj");
    worktree.toFile().mkdirs();
    Files.writeString(worktree.resolve("CLAUDE.md"), "project rules");
    Files.writeString(worktree.resolve("CLAUDE.local.md"), "personal rules");

    var runtime = claudeRuntime().build(new FakeClock());

    assertThatThrownBy(() -> runtime.files().systemKnowledgeFile(worktree))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("CLAUDE.local.md");
  }
}
