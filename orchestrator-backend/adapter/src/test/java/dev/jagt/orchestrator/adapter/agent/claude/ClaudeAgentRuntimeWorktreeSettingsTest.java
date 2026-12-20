package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class ClaudeAgentRuntimeWorktreeSettingsTest {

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
}
