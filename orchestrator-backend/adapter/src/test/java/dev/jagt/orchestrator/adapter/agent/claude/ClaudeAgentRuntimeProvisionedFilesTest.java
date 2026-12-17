package dev.jagt.orchestrator.adapter.agent.claude;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class ClaudeAgentRuntimeProvisionedFilesTest {

  @TempDir private Path root;

  private ProvisionedWorktreeModel world;

  @BeforeEach
  void provision() {
    world = ProvisionedWorktreeModel.in(root);
  }

  @Test
  void declaresTheJagtMcpServerOverHttpWithThisWorktreeAsTheCaller() throws Exception {
    var config =
        new JsonMapper()
            .readTree(Files.readString(world.worktree().resolve(".mcp.json")))
            .path("mcpServers")
            .path("jagt-orchestrator");
    assertThat(config.path("type").asString("")).isEqualTo("http");
    assertThat(config.path("url").asString("")).isEqualTo("http://localhost:8290/mcp");
    assertThat(config.path("headers").path("X-Working-Directory").asString(""))
        .isEqualTo(world.worktree().toAbsolutePath().normalize().toString());
  }

  @Test
  void writesTheSettingsFileAsOneJsonObjectWithEveryKeyTheSessionReads() {
    assertThat(world.settings().propertyNames())
        .containsExactlyInAnyOrder(
            "hooks",
            "env",
            "enableAllProjectMcpServers",
            "autoMemoryEnabled",
            "idleCompaction",
            "permissions");
    assertThat(world.settings().path("enableAllProjectMcpServers").asBoolean(false)).isTrue();
    assertThat(world.settings().path("hooks").propertyNames())
        .containsExactlyInAnyOrder(
            "Notification",
            "SessionEnd",
            "SessionStart",
            "Stop",
            "UserPromptSubmit",
            "StopFailure",
            "PermissionRequest",
            "PreToolUse");
  }

  @Test
  void leavesNoStdioProxyInTheWorktree() throws Exception {
    assertThat(world.worktree().resolve("mcp_client.js")).doesNotExist();
  }

  @Test
  void aliasesClaudeMdToTheSharedSystemKnowledgeFileSoOnlyOneCopyExists() throws Exception {
    Files.writeString(world.worktree().resolve(AgentFiles.KNOWLEDGE_FILE), "system knowledge");

    assertThat(Files.readString(world.worktree().resolve("CLAUDE.md")))
        .isEqualTo("system knowledge");
  }
}
