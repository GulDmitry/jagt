package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.adapter.agent.hook.ClaudeSettingsJson;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class ClaudeAgentRuntimeSettingsTest {

  @Test
  void pinsConfiguredOutputStyleInGeneratedAgentSettings() {
    String json = ClaudeSettingsJson.settingsJson("team:Engineer", List.of(), List.of());

    String style = new JsonMapper().readTree(json).path("outputStyle").asString(null);

    assertThat(style).isEqualTo("team:Engineer");
  }

  @Test
  void preApprovesTheJagtToolsAndTheAgentsGitInGeneratedAgentSettings() {
    String json = ClaudeSettingsJson.settingsJson(null, List.of(), List.of());

    List<String> allow = new ArrayList<>();
    new JsonMapper()
        .readTree(json)
        .path("permissions")
        .path("allow")
        .forEach(n -> allow.add(n.asString("")));

    assertThat(allow).contains("mcp__jagt-orchestrator", "Bash(git:*)");
  }

  @Test
  void preApprovesTheConfiguredToolsBesideJagtsOwnInGeneratedAgentSettings() {
    String json =
        ClaudeSettingsJson.settingsJson(null, List.of(), List.of("mcp__host__open_request"));

    List<String> allow = new ArrayList<>();
    new JsonMapper()
        .readTree(json)
        .path("permissions")
        .path("allow")
        .forEach(n -> allow.add(n.asString("")));

    assertThat(allow)
        .containsExactly("mcp__jagt-orchestrator", "Bash(git:*)", "mcp__host__open_request");
  }

  @Test
  void disablesConfiguredPluginsInGeneratedAgentSettings() {
    String json =
        ClaudeSettingsJson.settingsJson(
            null, List.of("jdtls-lsp@claude-plugins-official"), List.of());

    boolean enabled =
        new JsonMapper()
            .readTree(json)
            .path("enabledPlugins")
            .path("jdtls-lsp@claude-plugins-official")
            .asBoolean(true);

    assertThat(enabled).isFalse();
  }

  @Test
  void writesTheConfiguredOutputStyleAndDisabledPluginsIntoTheWorktreeSettings(@TempDir Path root)
      throws Exception {
    Path worktree = root.resolve("ABC-1-proj");
    worktree.toFile().mkdirs();

    claudeRuntime()
        .withProperties(new ClaudeProperties("claude", "", "team:Engineer", List.of("lsp@market")))
        .build(new FakeClock())
        .provisioning()
        .provisionWorktree(AgentWorktree.of(worktree, root));

    var settings =
        new JsonMapper()
            .readTree(Files.readString(worktree.resolve(".claude/settings.local.json")));
    assertThat(settings.path("outputStyle").asString("")).isEqualTo("team:Engineer");
    assertThat(settings.path("enabledPlugins").path("lsp@market").asBoolean(true)).isFalse();
  }

  @Test
  void excludesTheRuleFilesAboveTheWorktreeAndNoneInsideIt(@TempDir Path root) throws Exception {
    Path worktree = root.resolve("data").resolve("ABC-1-proj");
    Files.createDirectories(worktree);
    for (String name : List.of("CLAUDE.md", "CLAUDE.local.md", "AGENTS.md")) {
      Files.writeString(root.resolve(name), "rules");
    }
    Files.writeString(root.resolve("data").resolve("AGENTS.md"), "rules");
    Files.writeString(worktree.resolve("AGENTS.md"), "own rules");

    claudeRuntime()
        .build(new FakeClock())
        .provisioning()
        .provisionWorktree(AgentWorktree.of(worktree, root));

    List<String> excludes = new ArrayList<>();
    new JsonMapper()
        .readTree(Files.readString(worktree.resolve(".claude/settings.local.json")))
        .path("claudeMdExcludes")
        .forEach(n -> excludes.add(n.asString("")));
    assertThat(excludes)
        .contains(
            root.resolve("CLAUDE.md").toString(),
            root.resolve("CLAUDE.local.md").toString(),
            root.resolve("AGENTS.md").toString(),
            root.resolve("data").resolve("AGENTS.md").toString())
        .doesNotContain(worktree.resolve("AGENTS.md").toString());
  }

  @Test
  void writesNoExcludesWhereNoFolderAboveTheWorktreeHoldsAnyRuleFile(@TempDir Path root)
      throws Exception {
    Path worktree = root.resolve("ABC-1-proj");
    Files.createDirectories(worktree);

    claudeRuntime()
        .build(new FakeClock())
        .provisioning()
        .provisionWorktree(AgentWorktree.of(worktree, root));

    assertThat(
            new JsonMapper()
                .readTree(Files.readString(worktree.resolve(".claude/settings.local.json")))
                .has("claudeMdExcludes"))
        .isFalse();
  }

  @Test
  void readsTheOutputStyleAndDisabledPluginsFromTheClaudeSectionOfTheConfig() {
    var env =
        new org.springframework.mock.env.MockEnvironment()
            .withProperty("orchestrator.claude.outputStyle", "terse")
            .withProperty("orchestrator.claude.disabledPlugins[0]", "lsp@market");

    ClaudeProperties bound =
        org.springframework.boot.context.properties.bind.Binder.get(env)
            .bind("orchestrator.claude", ClaudeProperties.class)
            .get();

    assertThat(bound.outputStyle()).isEqualTo("terse");
    assertThat(bound.disabledPlugins()).containsExactly("lsp@market");
  }

  @Test
  void skipsBlankPluginsInGeneratedAgentSettings() {
    String json =
        ClaudeSettingsJson.settingsJson(
            null, List.of("  ", "jdtls-lsp@claude-plugins-official"), List.of());

    var plugins = new JsonMapper().readTree(json).path("enabledPlugins");

    assertThat(plugins.size()).isEqualTo(1);
    assertThat(plugins.has("jdtls-lsp@claude-plugins-official")).isTrue();
  }

  @Test
  void skipsBlankToolsInGeneratedAgentSettings() {
    String json =
        ClaudeSettingsJson.settingsJson(
            null, List.of(), List.of("  ", " mcp__host__open_request "));

    List<String> allow = new ArrayList<>();
    new JsonMapper()
        .readTree(json)
        .path("permissions")
        .path("allow")
        .forEach(n -> allow.add(n.asString("")));

    assertThat(allow)
        .containsExactly("mcp__jagt-orchestrator", "Bash(git:*)", "mcp__host__open_request");
  }

  @Test
  void declaresTheFilesItGeneratesAndTheOnesTheStatusLeavesOut() {
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.files().generatedFiles())
        .containsExactly(".mcp.json", ".claude/settings.local.json");
    assertThat(runtime.files().projectAgentFiles()).containsExactly("AGENTS.md", "CLAUDE.md");
    assertThat(runtime.files().statusExclusions())
        .containsExactly(".mcp.json", ".claude/", "CLAUDE.md", "CLAUDE.local.md");
  }
}
