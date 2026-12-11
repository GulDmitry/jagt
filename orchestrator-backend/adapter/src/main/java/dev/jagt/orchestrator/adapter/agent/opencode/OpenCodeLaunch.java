package dev.jagt.orchestrator.adapter.agent.opencode;

import static dev.jagt.orchestrator.adapter.agent.WorktreeWiring.shellQuote;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * How an OpenCode session starts: {@code OPENCODE_CONFIG} points at jagt's own file and the
 * project's config is disabled, so a repository's {@code opencode.json} is neither read nor
 * overwritten.
 */
@RequiredArgsConstructor
final class OpenCodeLaunch implements AgentLaunch {

  private static final String PLAN_AGENT = "{\"default_agent\":\"plan\"}";

  private final SessionBrief brief;
  private final OpenCodeProperties opencode;

  @Override
  public String launchCommand(Path worktree, LaunchMode mode) {
    return launchCommand(worktree, mode, "", brief.line(Step.START));
  }

  @Override
  public String launchCommand(
      Path worktree, LaunchMode mode, String model, @Nullable String prompt) {
    return "OPENCODE_CONFIG="
        + shellQuote(worktree.resolve(OpenCodeProvisioning.CONFIG_FILE).toString())
        + " OPENCODE_DISABLE_PROJECT_CONFIG=1"
        + (mode == LaunchMode.PLAN ? " OPENCODE_CONFIG_CONTENT=" + shellQuote(PLAN_AGENT) : "")
        + " "
        + opencode.command()
        + " --standalone --prompt "
        + shellQuote(prompt);
  }

  @Override
  public Optional<String> shellEscape() {
    return Optional.of("!");
  }
}
