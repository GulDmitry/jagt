package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.assistant.TicketReader;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.RepoChange;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Whether a task's item has reached the stage that ends it. Closing deletes a worktree with nobody
 * watching, so every answer short of a clean yes leaves the task exactly where it was: an
 * unreadable stage, a worktree holding work nobody has committed, and a worktree git could not
 * answer for are all reasons not to.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TrackerClose {

  private final TicketReader tickets;
  private final TrackerWorkflow workflow;
  private final WorktreeChanges changes;

  /** Whether the task is named after an item the tracker holds. */
  public boolean watches(String taskId) {
    return workflow.isItemKey(taskId);
  }

  public boolean closes(String taskId, TaskState task) {
    Answer<TicketFacts> read = tickets.read(taskId);
    tickets.charge(taskId, read.usage());
    Optional<TicketFacts> facts = read.facts().filter(TicketFacts::usable);
    if (facts.isEmpty() || facts.get().trackerStatus().isBlank()) {
      log.atWarn()
          .setMessage("close stage unreadable")
          .addKeyValue("task", taskId)
          .addKeyValue(
              "cause",
              read.facts().isEmpty()
                  ? "the read never reached the tracker"
                  : "the item came back with no workflow status")
          .log();
      return false;
    }
    return workflow.closesWork(facts.get()) && worktreeCanGo(taskId, task);
  }

  private boolean worktreeCanGo(String taskId, TaskState task) {
    Optional<String> cause =
        changes.snapshot(task).values().stream()
            .flatMap(change -> heldBy(change).stream())
            .findFirst();
    cause.ifPresent(held ->
        log.atWarn()
            .setMessage("close held back")
            .addKeyValue("task", taskId)
            .addKeyValue("cause", held)
            .log());
    return cause.isEmpty();
  }

  private static Optional<String> heldBy(RepoChange change) {
    return switch (change) {
      case RepoChange.Read read when read.uncommitted() ->
          Optional.of(
              "the worktree of "
                  + read.project().value()
                  + " holds work nobody has committed, and closing deletes it");
      case RepoChange.Read _ -> Optional.empty();
      case RepoChange.Unreadable unreadable ->
          Optional.of(
              "git could not say whether the worktree of "
                  + unreadable.project().value()
                  + " holds uncommitted work");
      case null -> throw new IllegalStateException("no snapshot");
    };
  }
}
