package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.agent.hook.ClaudeSettingsJson;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.Sandbox;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ClaudeAgentRuntimeWriteAccessTest {

  @Test
  void letsTheSessionEditWhereverItsShellMayWrite(@TempDir Path root) throws Exception {
    Path worktree = root.resolve("ABC-1-proj");
    worktree.toFile().mkdirs();

    claudeRuntime()
        .build(new FakeClock())
        .provisioning()
        .provisionWorktree(
            AgentWorktree.of(worktree, root)
                .withSandbox(
                    Sandbox.on(List.of(Path.of("/w/ABC-1"), Path.of("/notes")), List.of())));

    List<String> allow = new ArrayList<>();
    new JsonMapper()
        .readTree(Files.readString(worktree.resolve(".claude/settings.local.json")))
        .path("permissions")
        .path("allow")
        .forEach(n -> allow.add(n.asString("")));
    assertThat(allow).contains("Edit(//w/ABC-1/**)", "Edit(//notes/**)");
  }

  @Test
  void letsRunningSessionReachDirectoryThatAppearedSinceItStarted(@TempDir Path root)
      throws Exception {
    Path worktree = Files.createDirectories(root.resolve("ABC-1-proj"));
    Path deploy = Files.createDirectories(root.resolve("ABC-1-deploy"));
    var runtime = claudeRuntime().build(new FakeClock());
    runtime.provisioning().provisionWorktree(AgentWorktree.of(worktree, root));

    AgentProvisioning.Admission admission = runtime.provisioning().admit(worktree, deploy);

    var permissions =
        new JsonMapper()
            .readTree(Files.readString(worktree.resolve(".claude/settings.local.json")))
            .path("permissions");
    List<String> allow = new ArrayList<>();
    permissions.path("allow").forEach(n -> allow.add(n.asString("")));
    List<String> directories = new ArrayList<>();
    permissions.path("additionalDirectories").forEach(n -> directories.add(n.asString("")));
    assertThat(admission).isEqualTo(AgentProvisioning.Admission.GRANTED);
    assertThat(allow).contains("mcp__jagt-orchestrator", "Edit(/" + deploy.toRealPath() + "/**)");
    assertThat(directories).containsExactly(deploy.toRealPath().toString());
  }

  @Test
  void letsSandboxedSessionWriteInDirectoryItWasAdmittedTo(@TempDir Path root) throws Exception {
    Path worktree = Files.createDirectories(root.resolve("ABC-1-proj"));
    Path deploy = Files.createDirectories(root.resolve("ABC-1-deploy"));
    var runtime = claudeRuntime().build(new FakeClock());
    runtime
        .provisioning()
        .provisionWorktree(
            AgentWorktree.of(worktree, root)
                .withSandbox(Sandbox.on(List.of(Path.of("/w/ABC-1")), List.of())));

    runtime.provisioning().admit(worktree, deploy);

    List<String> writable = new ArrayList<>();
    new JsonMapper()
        .readTree(Files.readString(worktree.resolve(".claude/settings.local.json")))
        .path("sandbox")
        .path("filesystem")
        .path("allowWrite")
        .forEach(n -> writable.add(n.asString("")));
    assertThat(writable).containsExactly("/w/ABC-1", deploy.toRealPath().toString());
  }

  @Test
  void grantsDirectoryNotThereYetAsPathRuleAlone(@TempDir Path root) throws Exception {
    Path worktree = Files.createDirectories(root.resolve("ABC-1-proj"));
    var runtime = claudeRuntime().build(new FakeClock());
    runtime.provisioning().provisionWorktree(AgentWorktree.of(worktree, root));

    runtime.provisioning().admit(worktree, Path.of("/src/ABC-1-deploy"));

    var permissions =
        new JsonMapper()
            .readTree(Files.readString(worktree.resolve(".claude/settings.local.json")))
            .path("permissions");
    List<String> allow = new ArrayList<>();
    permissions.path("allow").forEach(n -> allow.add(n.asString("")));
    assertThat(allow).contains("Read(//src/ABC-1-deploy/**)", "Edit(//src/ABC-1-deploy/**)");
    assertThat(permissions.has("additionalDirectories")).isFalse();
  }

  @Test
  void admitsNothingWhereItProvisionedNothing(@TempDir Path root) throws Exception {
    Path worktree = Files.createDirectories(root.resolve("ABC-1-proj"));
    var runtime = claudeRuntime().build(new FakeClock());

    AgentProvisioning.Admission admission =
        runtime.provisioning().admit(worktree, Path.of("/src/ABC-1-deploy"));

    assertThat(admission).isEqualTo(AgentProvisioning.Admission.UNPROVISIONED);
  }

  @Test
  void confinesTheShellsWritesToTheTaskWithEveryHostReachable() {
    String json =
        ClaudeSettingsJson.settingsJson(
            null,
            List.of(),
            List.of(),
            ClaudeSettingsJson.sandboxJson(
                Sandbox.on(
                    List.of(Path.of("/w/ABC-42"), Path.of("/repo/.git")), List.of("ssh *"))));

    JsonNode sandbox = new JsonMapper().readTree(json).path("sandbox");

    assertThat(sandbox)
        .isEqualTo(
            new JsonMapper()
                .readTree(
                    """
                    {"enabled":true,"failIfUnavailable":true,"autoAllowBashIfSandboxed":true,\
                    "allowUnsandboxedCommands":true,"enableWeakerNetworkIsolation":true,"excludedCommands":["ssh *"],\
                    "filesystem":{"allowWrite":["/w/ABC-42","/repo/.git"]},\
                    "network":{"allowedDomains":["*"],"allowLocalBinding":true,"allowAllUnixSockets":true}}\
                    """));
  }

  @Test
  void leavesTheShellUnsandboxedWhenTheSandboxIsOff() {
    String json =
        ClaudeSettingsJson.settingsJson(
            null, List.of(), List.of(), ClaudeSettingsJson.sandboxJson(Sandbox.off()));

    assertThat(new JsonMapper().readTree(json).has("sandbox")).isFalse();
  }

  @Test
  void allowsWorkspaceSessionToWriteItsWorkspaceAndRunItsCommandsAfterThePrompt(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/brief.md"), "## start\n\ngo\n");
    var runtime = claudeRuntime().withBriefRoot(root.toString()).build(new FakeClock());

    assertThat(
            runtime
                .launch()
                .workspaceCommand(
                    Path.of("/ws"),
                    "",
                    "p",
                    new CheckerReader.Workspace(Path.of("/ws"), List.of("npx test"))))
        .isEqualTo(
            "CLAUDE_CODE_AUTO_COMPACT_WINDOW=300000 claude 'p' --allowedTools 'Read' 'Grep' 'Gl"
                + "ob'"
                + " 'Write(//ws/**)' 'Edit(//ws/**)' 'Bash(npx test:*)'");
  }

  @Test
  void grantsTheSameDirectoryOnlyOnceHoweverOftenItIsAdmitted(@TempDir Path root) throws Exception {
    Path worktree = Files.createDirectories(root.resolve("ABC-1-proj"));
    Path deploy = Files.createDirectories(root.resolve("ABC-1-deploy"));
    var runtime = claudeRuntime().build(new FakeClock());
    runtime.provisioning().provisionWorktree(AgentWorktree.of(worktree, root));

    runtime.provisioning().admit(worktree, deploy);
    runtime.provisioning().admit(worktree, deploy);

    var allow =
        new JsonMapper()
            .readTree(Files.readString(worktree.resolve(".claude/settings.local.json")))
            .path("permissions")
            .path("allow");
    List<String> reads = new ArrayList<>();
    allow.forEach(n -> reads.add(n.asString("")));
    assertThat(reads).filteredOn(rule -> rule.startsWith("Read(/")).hasSize(1);
  }
}
