package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.service.session.OfferedModels;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.service.worktree.TaskSpecs;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.review.RoundTrail;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Why a session may not hand its round back yet, which only the worktree can say. */
@Service
@RequiredArgsConstructor
@Slf4j
public class HandBackDue {

  private final WorktreeDiffs worktreeChanges;
  private final TaskSpecs specs;
  private final OfferedModels offeredModels;

  public Optional<String> invalid(TaskState task) {
    return FileIo.read(Path.of(task.placement().worktreePath()).resolve(Artifact.NOTES.fileName()))
        .flatMap(notes ->
            TaskNotes.unknownModel(notes, offeredModels.agentName(), offeredModels.names()));
  }

  public Optional<String> owed(String taskId, TaskState task) {
    return notesOwed(task).or(() -> repliesOwed(task)).or(() -> specs.owed(taskId, task));
  }

  private Optional<String> repliesOwed(TaskState task) {
    return unanswered(task)
        .map(round ->
            round.threads()
                + " thread(s) were relayed and "
                + Artifact.REPLIES.fileName()
                + " was not written since: write a block for each thread awaiting your answer,"
                + " whatever the checks say, then hand back");
  }

  /** The newest relayed round whose threads the session has written no block for since. */
  public Optional<RoundTrail.Round> unanswered(TaskState task) {
    return task.round().trailOrNone().rounds().stream()
        .reduce((_, second) -> second)
        .filter(round -> round.threads() > 0)
        .filter(round ->
            task.standing().history().stream()
                .noneMatch(step -> StageStatuses.shipping(step.status()) && step.at() > round.at()))
        .filter(round ->
            olderThan(
                round.at(),
                Path.of(task.placement().worktreePath()).resolve(Artifact.REPLIES.fileName())));
  }

  private static boolean olderThan(long relayedAt, Path file) {
    if (!Files.exists(file)) {
      return true;
    }
    try {
      return Files.getLastModifiedTime(file).toMillis() < relayedAt;
    } catch (IOException e) {
      log.atWarn()
          .setMessage("file stat failed")
          .addKeyValue("path", file)
          .addKeyValue("cause", Causes.of(e))
          .log();
      return false;
    }
  }

  private Optional<String> notesOwed(TaskState task) {
    Path worktree = Path.of(task.placement().worktreePath());
    return TaskNotes.owed(worktree)
        .or(() ->
            worktreeChanges
                .agentFileLinesAdded(task)
                .map(added -> TaskNotes.agentFileOwed(worktree, added))
                .orElse(
                    Optional.of(
                        "jagt could not count the lines this task added to the project's agent"
                            + " file")));
  }
}
