package dev.jagt.orchestrator.adapter.agent.role;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SharedKnowledgeFilesTest {

  @Test
  void briefsTheAgentThroughTheSharedKnowledgeFileInItsWorktree() {
    assertThat(new SharedKnowledgeFiles().systemKnowledgeFile(Path.of("/w/does-not-exist")))
        .isEqualTo(Path.of("/w/does-not-exist/AGENTS.md"));
  }

  @Test
  void refusesToBriefAnAgentWhoseOnlyMemoryFileTheRepositoryAlreadyOwns(@TempDir Path worktree)
      throws Exception {
    Files.writeString(worktree.resolve(AgentFiles.KNOWLEDGE_FILE), "project rules");

    assertThatThrownBy(() -> new SharedKnowledgeFiles().systemKnowledgeFile(worktree))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining(AgentFiles.KNOWLEDGE_FILE);
  }
}
