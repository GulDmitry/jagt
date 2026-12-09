package dev.jagt.orchestrator.adapter.agent;

import static dev.jagt.orchestrator.adapter.agent.AbstractAgentRuntime.shellQuote;

import dev.jagt.orchestrator.adapter.assistant.ClaudeToolScope;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/** The command lines that start and revive a Claude session. */
final class ClaudeLaunchCommands {

  /**
   * Every turn rereads the whole context, so a task session left to grow to its 1M window pays for
   * it each time.
   */
  static final int COMPACT_AT_TOKENS = 300_000;

  /**
   * On the command as well as in the settings, which a worktree provisioned before them does not
   * carry.
   */
  private static final String COMPACT_ENV =
      "CLAUDE_CODE_AUTO_COMPACT_WINDOW=" + COMPACT_AT_TOKENS + " ";

  private ClaudeLaunchCommands() {}

  static String launch(
      ClaudeContext context, Path worktree, @Nullable String model, @Nullable String prompt) {
    return COMPACT_ENV
        + context.claude().command()
        + pinnedServers(context, worktree)
        + (model == null || model.isBlank() ? "" : " --model " + shellQuote(model.strip()))
        + " "
        + shellQuote(prompt);
  }

  /** The allow rules follow the prompt: the flag takes every word up to the next option. */
  static String workspace(
      ClaudeContext context,
      Path root,
      String model,
      String prompt,
      CheckerReader.Workspace reach) {
    return launch(context, root, model, prompt)
        + " --allowedTools "
        + ClaudeToolScope.of(List.of(), List.of(), List.of(), false, Optional.of(reach))
            .allow()
            .stream()
            .map(AbstractAgentRuntime::shellQuote)
            .collect(Collectors.joining(" "));
  }

  static String revive(ClaudeContext context, Path worktree) {
    return COMPACT_ENV
        + context.claude().command()
        + pinnedServers(context, worktree)
        + " --continue "
        + shellQuote(context.brief().line(Step.REVIVE));
  }

  static String startPrompt(ClaudeContext context) {
    return context.brief().line(Step.START);
  }

  /**
   * Strict drops the worktree's own `.mcp.json` too, so jagt's server is named beside the pinned
   * ones. The flag comes after the files: `--mcp-config` takes every word up to the next option,
   * the prompt included.
   */
  private static String pinnedServers(ClaudeContext context, Path worktree) {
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
