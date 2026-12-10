package dev.jagt.orchestrator.port.agent.role;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class AgentFilesTest {

  @Test
  void leavesTheRepositorysAgentFileForTheNextTaskToReadByDefault() {
    AgentFiles files = worktree -> worktree.resolve("AGENTS.md");

    assertThat(files.projectAgentFiles()).containsExactly("AGENTS.md");
    assertThat(files.briefedFile(Path.of("/wt"))).isEqualTo(Path.of("/wt/AGENTS.md"));
  }
}
