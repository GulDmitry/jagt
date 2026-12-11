package dev.jagt.orchestrator.adapter.agent.codex;

import static dev.jagt.orchestrator.adapter.agent.WorktreeWiring.shellQuote;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** How a Codex session starts: its home inside the worktree, the model and the prompt. */
@RequiredArgsConstructor
final class CodexLaunch implements AgentLaunch {

  private final SessionBrief brief;
  private final CodexProperties codex;

  @Override
  public String launchCommand(Path worktree, LaunchMode mode) {
    return launchCommand(worktree, mode, "", brief.line(Step.START));
  }

  @Override
  public String launchCommand(
      Path worktree, LaunchMode mode, String model, @Nullable String prompt) {
    // A read-only sandbox IS plan mode here: the agent can reason but cannot touch the files.
    return "CODEX_HOME="
        + shellQuote(CodexHome.of(worktree).toString())
        + " "
        + codex.command()
        + (mode == LaunchMode.PLAN ? " --sandbox read-only" : "")
        + (model == null || model.isBlank() ? "" : " -m " + shellQuote(model.strip()))
        + " "
        + shellQuote(prompt);
  }

  @Override
  public Optional<String> shellEscape() {
    return Optional.of("!");
  }
}
