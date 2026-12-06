package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Component;

/** The two readers of a round a panel works from: what it quotes, and what it was read over. */
@Component
public record RoundSources(RoundQuotes quotes, RoundFingerprints fingerprints) {

  static List<Path> worktrees(TaskState task) {
    return task.repos().stream().map(TaskRepo::worktreePath).map(Path::of).toList();
  }
}
