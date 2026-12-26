package dev.jagt.orchestrator.adapter.agent.codex;

import static dev.jagt.orchestrator.adapter.agent.codex.TestCodexRuntimeBuilder.codexRuntime;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Sandbox;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CodexAgentRuntimeTest {

  private final SessionBrief brief = mock(SessionBrief.class);

  @Nested
  class LaunchAndModel {
    @Test
    void launchesTheCodexCliAgainstTheWorktreesOwnCodexHome() {
      when(brief.line(Step.START)).thenReturn("Read AGENTS.md and work");
      var runtime = codexRuntime().build(brief);

      assertThat(runtime.launch().launchCommand(Path.of("/wt/ABC-1-proj"), LaunchMode.WORK))
          .isEqualTo("CODEX_HOME='/wt/ABC-1-proj/.jagt/codex' codex 'Read AGENTS.md and work'");
    }

    @Test
    void tellsCodexTheModelItIsGivenAndNoneWhenBlank() {
      when(brief.line(Step.START)).thenReturn("go");
      var runtime = codexRuntime().build(brief);

      assertThat(
              runtime
                  .launch()
                  .launchCommand(Path.of("/wt/ABC-1-proj"), LaunchMode.WORK, " gpt-5 ", "go"))
          .isEqualTo("CODEX_HOME='/wt/ABC-1-proj/.jagt/codex' codex -m 'gpt-5' 'go'");
      assertThat(
              runtime.launch().launchCommand(Path.of("/wt/ABC-1-proj"), LaunchMode.WORK, " ", "go"))
          .isEqualTo("CODEX_HOME='/wt/ABC-1-proj/.jagt/codex' codex 'go'");
    }

    @Test
    void fallsBackToTheCliNameWhereTheConfiguredCommandIsBlank() {
      assertThat(new CodexProperties("  ").command()).isEqualTo("codex");
    }

    @Test
    void keepsConfiguredCommand() {
      assertThat(new CodexProperties("/opt/bin/codex").command()).isEqualTo("/opt/bin/codex");
    }

    @Test
    void namesItselfCodexWhereTheBoardSaysWhichAgentRuns() {
      assertThat(new CodexAgentRuntime(mock(OrchestratorPaths.class)).displayName())
          .isEqualTo("Codex");
    }

    @Test
    void answersTheCliNameCodex() {
      assertThat(new CodexAgentRuntime(mock(OrchestratorPaths.class)).cli()).isEqualTo("codex");
    }
  }

  @Nested
  class PlanAndApproval {
    @Test
    void runsReadOnlyInPlanModeSoTheAgentCannotTouchFilesBeforeTheHumanApproves() {
      when(brief.line(Step.START)).thenReturn("go");
      var runtime = codexRuntime().build(brief);

      assertThat(runtime.launch().launchCommand(Path.of("/wt/ABC-1-proj"), LaunchMode.PLAN))
          .isEqualTo("CODEX_HOME='/wt/ABC-1-proj/.jagt/codex' codex --sandbox read-only 'go'");
    }

    @Test
    void runsWithoutApprovalPromptsBecauseNobodyWatchesTheTmuxWindow(@TempDir Path root)
        throws Exception {
      Path worktree = root.resolve("ABC-1-proj");
      worktree.toFile().mkdirs();
      codexRuntime()
          .build(brief)
          .provisioning()
          .provisionWorktree(AgentWorktree.of(worktree, root));

      assertThat(Files.readString(worktree.resolve(".jagt/codex/config.toml")))
          .contains("approval_policy = \"never\"");
    }
  }

  @Nested
  class RepositoryFileGuards {
    @Test
    void refusesToStartAnAgentWhoseOnlyMemoryFileTheRepositoryAlreadyOwns(@TempDir Path root)
        throws Exception {
      Path worktree = root.resolve("ABC-1-proj");
      worktree.toFile().mkdirs();
      Files.writeString(worktree.resolve(AgentFiles.KNOWLEDGE_FILE), "project rules");

      var runtime = codexRuntime().build(brief);

      assertThatThrownBy(() -> runtime.files().systemKnowledgeFile(worktree))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining(AgentFiles.KNOWLEDGE_FILE);
    }

    @Test
    void refusesToWireAnAgentOntoScriptTheRepositoryAlreadyShipsUnderThatName(@TempDir Path root)
        throws Exception {
      Path worktree = root.resolve("ABC-1-proj");
      worktree.toFile().mkdirs();
      Files.writeString(worktree.resolve("mcp_client.js"), "the project's own script");

      var runtime = codexRuntime().build(brief);

      assertThatThrownBy(
              () -> runtime.provisioning().provisionWorktree(AgentWorktree.of(worktree, root)))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("mcp_client.js");
    }

    @Test
    void leavesCodexConfigTheRepositoryShipsExactlyAsItCheckedOut(@TempDir Path root)
        throws Exception {
      Path worktree = root.resolve("ABC-1-proj");
      Files.createDirectories(worktree.resolve(".codex"));
      Files.writeString(
          worktree.resolve(".codex/config.toml"), "model = \"the project's own choice\"\n");

      codexRuntime()
          .build(brief)
          .provisioning()
          .provisionWorktree(AgentWorktree.of(worktree, root));

      assertThat(Files.readString(worktree.resolve(".codex/config.toml")))
          .isEqualTo("model = \"the project's own choice\"\n");
    }

    @Test
    void writesNoClaudeArtifactsIntoCodexWorktree(@TempDir Path root) {
      Path worktree = root.resolve("ABC-1-proj");
      worktree.toFile().mkdirs();
      codexRuntime()
          .build(brief)
          .provisioning()
          .provisionWorktree(AgentWorktree.of(worktree, root));

      assertThat(worktree.resolve(".mcp.json")).doesNotExist();
      assertThat(worktree.resolve(".claude")).doesNotExist();
      assertThat(worktree.resolve("CLAUDE.md")).doesNotExist();
    }
  }

  @Nested
  class McpBridge {
    @Test
    void declaresTheJagtMcpProxyInTheWorktreesConfigToml(@TempDir Path root) throws Exception {
      Path worktree = root.resolve("ABC-1-proj");
      worktree.toFile().mkdirs();
      codexRuntime()
          .build(brief)
          .provisioning()
          .provisionWorktree(AgentWorktree.of(worktree, root));

      assertThat(Files.readString(worktree.resolve(".jagt/codex/config.toml")))
          .contains("[mcp_servers.jagt-orchestrator]")
          .contains("args = [\"" + worktree.resolve("mcp_client.js") + "\"]");
    }

    @Test
    void pointsTheBridgeAtThePortTheBoardWasConfiguredToRunOn(@TempDir Path root) throws Exception {
      Path worktree = root.resolve("ABC-1-proj");
      worktree.toFile().mkdirs();
      codexRuntime()
          .withMcpUrl("http://127.0.0.1:9111/mcp")
          .build(brief)
          .provisioning()
          .provisionWorktree(AgentWorktree.of(worktree, root));

      assertThat(Files.readString(worktree.resolve(".jagt/codex/config.toml")))
          .contains("env = { MCP_SERVER_URL = \"http://127.0.0.1:9111/mcp\" }");
    }

    @Test
    void linksTheBridgeItsConfigNamesIntoTheWorktree(@TempDir Path root) throws Exception {
      Path worktree = root.resolve("ABC-1-proj");
      worktree.toFile().mkdirs();
      codexRuntime()
          .build(brief)
          .provisioning()
          .provisionWorktree(AgentWorktree.of(worktree, root));

      assertThat(Files.readSymbolicLink(worktree.resolve("mcp_client.js")))
          .isEqualTo(root.resolve("mcp_client.js"));
    }

    @Test
    void refusesToStartWithoutTheBridgeItIsTheOnlyRuntimeStillSpawning(@TempDir Path root) {
      assertThat(
              new CodexAgentRuntime(
                      new OrchestratorPaths(
                          OrchestratorProperties.defaults().withRoot(root.toString()),
                          FakeHost.machine()))
                  .problems())
          .extracting(Problem::key)
          .contains("orchestrator.agent.cli");
    }

    @Test
    void hasNothingToReportAboutTheBridgeOnceItIsThere(@TempDir Path root) throws Exception {
      Files.writeString(root.resolve("mcp_client.js"), "// bridge");

      assertThat(
              new CodexAgentRuntime(
                      new OrchestratorPaths(
                          OrchestratorProperties.defaults().withRoot(root.toString()),
                          FakeHost.machine()))
                  .problems())
          .extracting(Problem::key)
          .doesNotContain("orchestrator.agent.cli");
    }
  }

  @Nested
  class WriteSandbox {
    @Test
    void confinesWritesToTheTaskWithTheNetworkOpenWhenTheSandboxIsOn() {
      String toml =
          CodexProvisioning.configToml(
              Path.of("/w/ABC-42"),
              "http://127.0.0.1:8290/mcp",
              Sandbox.on(List.of(Path.of("/w/ABC-42"), Path.of("/repo/.git")), List.of()));

      assertThat(toml)
          .contains("approval_policy = \"never\"\nsandbox_mode = \"workspace-write\"\n")
          .endsWith(
              """
              [sandbox_workspace_write]
              network_access = true
              writable_roots = ["/w/ABC-42","/repo/.git"]
              """);
    }

    @Test
    void writesAnywhereWhenTheSandboxIsOff() {
      String toml =
          CodexProvisioning.configToml(
              Path.of("/w/ABC-42"), "http://127.0.0.1:8290/mcp", Sandbox.off());

      assertThat(toml)
          .contains("sandbox_mode = \"danger-full-access\"")
          .doesNotContain("[sandbox_workspace_write]");
    }
  }

  @Nested
  class SessionLogAndEscape {
    @Test
    void namesTheSessionLogInTheWorktreesOwnCodexHome(@TempDir Path worktree) throws Exception {
      Path rollout =
          Files.createDirectories(worktree.resolve(".jagt/codex/sessions/2026/11/06"))
              .resolve("rollout-a.jsonl");
      Files.writeString(rollout, "{}");
      var runtime = codexRuntime().build(brief);

      assertThat(runtime.transcript().sessionLogOf(worktree))
          .isEqualTo(new Reading.Read<>(rollout));
    }

    @Test
    void offersBangAsItsShellEscape() {
      assertThat(codexRuntime().build(brief).launch().shellEscape()).contains("!");
    }
  }
}
