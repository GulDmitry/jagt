package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.BuildOutput;
import dev.jagt.orchestrator.service.OneLine;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Runs a project's own command in a worktree and says how it failed, if it did. */
@Component
@RequiredArgsConstructor
public class WorktreeCommand {

  private final Processes processes;

  /** {@code {branch}} and {@code {worktree}} in {@code template} are filled before it runs. */
  public Outcome run(Path worktree, Duration limit, List<String> template, String branch) {
    List<String> command =
        template.stream()
            .map(
                part -> part.replace("{branch}", branch).replace("{worktree}", worktree.toString()))
            .toList();
    return new Outcome(command, failure(worktree, limit, command));
  }

  private @Nullable String failure(Path worktree, Duration limit, List<String> command) {
    try {
      Processes.Result result = processes.run(worktree, limit, command);
      return result.exitCode() == 0
          ? null
          : "exited " + result.exitCode() + "\n" + BuildOutput.tail(result);
    } catch (IllegalStateException e) {
      return "did not finish: " + OneLine.clipped(e.getMessage());
    }
  }

  /** {@code failure} is null where the command exited zero within its limit. */
  public record Outcome(List<String> command, @Nullable String failure) {}
}
