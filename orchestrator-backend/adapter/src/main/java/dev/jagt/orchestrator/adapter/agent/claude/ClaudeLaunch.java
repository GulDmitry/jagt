package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.WorktreeWiring.shellQuote;
import static dev.jagt.orchestrator.adapter.agent.hook.ClaudeSettingsJson.COMPACT_AT_TOKENS;

import dev.jagt.orchestrator.adapter.agent.ClaudeContext;
import dev.jagt.orchestrator.adapter.agent.WorktreeWiring;
import dev.jagt.orchestrator.adapter.agent.trust.ClaudeTrust;
import dev.jagt.orchestrator.adapter.assistant.ClaudeToolScope;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** How a Claude session is started and re-entered. */
@RequiredArgsConstructor
final class ClaudeLaunch implements AgentLaunch {

  /**
   * On the command as well as in the settings, which a worktree provisioned before them does not
   * carry.
   */
  private static final String COMPACT_ENV =
      "CLAUDE_CODE_AUTO_COMPACT_WINDOW=" + COMPACT_AT_TOKENS + " ";

  private final ClaudeContext context;
  private final ClaudeTranscript transcript;

  @Override
  public String launchCommand(Path worktree, LaunchMode mode) {
    return launchCommand(worktree, mode, "");
  }

  @Override
  public String launchCommand(Path worktree, LaunchMode mode, String model) {
    return launchCommand(worktree, mode, model, context.brief().line(Step.START));
  }

  @Override
  public String launchCommand(
      Path worktree, LaunchMode mode, String model, @Nullable String prompt) {
    return command(worktree, new Rung("", model, ""), prompt);
  }

  @Override
  public String sessionCommand(Path worktree, LaunchMode mode, Rung rung) {
    return command(worktree, rung, context.brief().line(Step.START));
  }

  private String command(Path worktree, Rung rung, @Nullable String prompt) {
    return base(worktree)
        + (rung.model().isBlank() ? "" : " --model " + shellQuote(rung.model()))
        + (rung.effort().isBlank() ? "" : " --effort " + shellQuote(rung.effort()))
        + " "
        + shellQuote(prompt);
  }

  /** The allow rules follow the prompt: the flag takes every word up to the next option. */
  @Override
  public String workspaceCommand(
      Path root, String model, String prompt, CheckerReader.Workspace reach) {
    return launchCommand(root, LaunchMode.WORK, model, prompt)
        + " --allowedTools "
        + ClaudeToolScope.of(List.of(), List.of(), List.of(), false, Optional.of(reach))
            .allow()
            .stream()
            .map(WorktreeWiring::shellQuote)
            .collect(Collectors.joining(" "));
  }

  /**
   * `--continue` exits where the worktree holds no conversation, so there the session starts
   * afresh.
   */
  @Override
  public String reviveCommand(Path worktree) {
    return transcript.sessionLogOf(worktree).isEmpty()
        ? launchCommand(worktree, LaunchMode.WORK)
        : base(worktree) + " --continue " + shellQuote(context.brief().line(Step.REVIVE));
  }

  @Override
  public void beforeLaunch(Path worktree) {
    ClaudeTrust.reaccept(ClaudeTrust.configFile(context.host()), worktree);
  }

  @Override
  public Optional<String> shellEscape() {
    return Optional.of("!");
  }

  private String base(Path worktree) {
    return COMPACT_ENV + context.claude().command() + pinnedServers(worktree);
  }

  /**
   * Strict drops the worktree's own `.mcp.json` too, so jagt's server is named beside the pinned
   * ones. The flag comes after the files: `--mcp-config` takes every word up to the next option,
   * the prompt included.
   */
  private String pinnedServers(Path worktree) {
    if (context.claude().mcpConfig().isEmpty()) {
      return "";
    }
    return " --mcp-config "
        + shellQuote(worktree.resolve(".mcp.json").toString())
        + " "
        + shellQuote(context.claude().mcpConfig())
        + " --strict-mcp-config";
  }
}
