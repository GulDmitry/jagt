package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.WorktreeWiring.symlink;
import static dev.jagt.orchestrator.adapter.agent.WorktreeWiring.write;

import dev.jagt.orchestrator.adapter.agent.ClaudeContext;
import dev.jagt.orchestrator.adapter.agent.McpEndpoint;
import dev.jagt.orchestrator.adapter.agent.hook.ClaudeAdmission;
import dev.jagt.orchestrator.adapter.agent.hook.ClaudeHooksJson;
import dev.jagt.orchestrator.adapter.agent.hook.ClaudeSettingsJson;
import dev.jagt.orchestrator.adapter.agent.role.AncestorRuleFiles;
import dev.jagt.orchestrator.adapter.agent.trust.ClaudeTrust;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import java.nio.file.Path;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/** What Claude needs written into, and removed from, a worktree. */
@RequiredArgsConstructor
final class ClaudeProvisioning implements AgentProvisioning {

  private final ClaudeContext context;
  private final ClaudeFiles files;

  @Override
  public void provisionWorktree(AgentWorktree worktree) {
    write(
        worktree.path().resolve(".mcp.json"),
        ClaudeSettingsJson.mcpJson(
            context.endpoints().mcp().url(), McpEndpoint.callerHeaderValue(worktree.path())));
    if (files.rootNamesFree(worktree.path())) {
      symlink(
          worktree.path().resolve(ClaudeFiles.MEMORY_FILE),
          worktree.path().resolve(AgentFiles.KNOWLEDGE_FILE));
    }
    write(
        worktree.path().resolve(".claude").resolve("settings.local.json"),
        ClaudeSettingsJson.settingsJson(
            context.claude().outputStyle(),
            context.claude().disabledPlugins(),
            Stream.concat(
                    worktree.allowedTools().stream(),
                    ClaudeSettingsJson.editRules(worktree.sandbox()))
                .toList(),
            ClaudeHooksJson.hooksJson(worktree.path(), context.endpoints().hooks()),
            ClaudeSettingsJson.sandboxJson(worktree.sandbox()),
            ClaudeSettingsJson.claudeMdExcludesJson(AncestorRuleFiles.above(worktree.path()))));
    ClaudeTrust.accept(ClaudeTrust.configFile(context.host()), worktree.path());
  }

  @Override
  public Admission admit(Path worktree, Path directory) {
    return ClaudeAdmission.admit(worktree, directory);
  }

  @Override
  public void retireWorktree(Path worktree) {
    ClaudeTrust.forget(ClaudeTrust.configFile(context.host()), worktree);
  }
}
