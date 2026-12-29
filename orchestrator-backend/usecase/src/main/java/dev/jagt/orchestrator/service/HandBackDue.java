package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.service.review.DraftBlocks;
import dev.jagt.orchestrator.service.review.ReplyBlocks;
import dev.jagt.orchestrator.service.session.OfferedModels;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.service.worktree.TaskSpecs;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.review.RoundTrail;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Why a session may not hand its round back yet, which only the worktree can say. */
@Slf4j
@Service
@RequiredArgsConstructor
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
    return notesOwed(task).or(() -> repliesOwed(taskId, task)).or(() -> specs.owed(taskId, task));
  }

  private Optional<String> repliesOwed(String taskId, TaskState task) {
    return unanswered(task)
        .map(round -> {
          logRefused(taskId, unmatched(round, task));
          return round.threads()
              + " thread(s) were relayed and "
              + Artifact.REPLIES.fileName()
              + " was not written since: write a block for each thread awaiting your answer,"
              + " whatever the checks say, then hand back";
        });
  }

  private static void logRefused(String taskId, List<String> unmatched) {
    log.atWarn()
        .setMessage("hand-back refused")
        .addKeyValue("task", taskId)
        .addKeyValue("reason", "replies missing")
        .addKeyValue("note", String.join(",", unmatched))
        .log();
  }

  /** The newest relayed round whose threads the session has written no block for since. */
  public Optional<RoundTrail.Round> unanswered(TaskState task) {
    return task.round().trailOrNone().rounds().stream()
        .reduce((_, second) -> second)
        .filter(round -> round.threads() > 0)
        .filter(round ->
            task.standing().history().stream()
                .noneMatch(step -> StageStatuses.shipping(step.status()) && step.at() > round.at()))
        .filter(round -> !answeredBy(round, task));
  }

  private static boolean answeredBy(RoundTrail.Round round, TaskState task) {
    return round.key().noteIds().isEmpty()
        ? !DraftBlocks.answeredNotes(task).isEmpty()
        : unmatched(round, task).isEmpty();
  }

  /**
   * The relayed threads no block answers. A thread of a host names a note a block heading links; a
   * thread read before any request exists names a hash no heading can carry, so it is answered by
   * the number of blocks under a heading linking none, a {@code file:line} one.
   */
  private static List<String> unmatched(RoundTrail.Round round, TaskState task) {
    Set<String> answered = DraftBlocks.answeredNotes(task);
    List<String> ids = round.key().noteIds();
    List<String> missing =
        new ArrayList<>(
            ids.stream()
                .filter(id -> isNote(id) && !answered.contains(ReplyBlocks.number(id)))
                .toList());
    List<String> hashed = ids.stream().filter(id -> !isNote(id)).toList();
    if (!hashed.isEmpty() && hashed.size() > DraftBlocks.unlinkedAnswers(task)) {
      missing.addAll(hashed);
    }
    return missing;
  }

  private static boolean isNote(String id) {
    String number = ReplyBlocks.number(id);
    return !number.isEmpty() && number.chars().allMatch(Character::isDigit);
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
