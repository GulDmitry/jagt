package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * The readers of a round a panel works from: what it quotes, what it was read over, and the commits
 * it was, how it reaches the ticket, and which changed files its plan leaves unsaid.
 */
@Component
public record RoundSources(
    RoundQuotes quotes,
    RoundFingerprints fingerprints,
    ReviewedRounds reviewed,
    TicketReaches ticket,
    PlanScope scope) {

  static List<Path> worktrees(TaskState task) {
    return task.repos().stream().map(TaskRepo::worktreePath).map(Path::of).toList();
  }
}
