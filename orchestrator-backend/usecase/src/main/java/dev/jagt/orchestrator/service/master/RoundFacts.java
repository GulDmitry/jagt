package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.NotesDue;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What jagt reads for a round once, so the roles judging it quote it rather than each read it
 * again.
 */
@Component
@RequiredArgsConstructor
public class RoundFacts {

  /** About 10k tokens of plan; a longer one is quoted by its head. */
  static final int PLAN_CHARS = 40_000;

  private final TicketTexts tickets;
  private final WorktreeDiffs changes;
  private final SessionRoles roles;
  private final ReviewedRounds reviewed;

  /** Empty until a read of the ticket came back, and again after a restart. */
  public Optional<String> ticket(String taskId) {
    return tickets.of(taskId);
  }

  /** What the task was opened with. */
  public String request(TaskState task) {
    return FileIo.read(
            Path.of(task.placement().worktreePath()).resolve(Artifact.REQUEST.fileName()))
        .orElse("")
        .strip();
  }

  /** The changes since the base, or since the last reviewed round's commits where they stand. */
  public String diff(TaskState task) {
    return changes.diff(task, reviewed.judgedHeads(task));
  }

  /** Each repository's HEAD, by project. */
  public Map<String, String> heads(TaskState task) {
    return changes.heads(task);
  }

  /** Every repository's changed paths; empty where git could not answer for one. */
  public Optional<List<String>> paths(TaskState task) {
    return changes.paths(task).map(paths -> paths.values().stream().flatMap(List::stream).toList());
  }

  public Optional<String> ownDiff(TaskState task) {
    return changes.ownDiff(task);
  }

  /** Blank where the session left none. */
  public String notes(TaskState task) {
    return QuoteCaps.head(
        FileIo.read(Path.of(task.placement().worktreePath()).resolve(Artifact.NOTES.fileName()))
            .orElse("")
            .strip(),
        NotesDue.MAX_CHARS);
  }

  /** Blank where the session wrote none. */
  public String plan(TaskState task) {
    return QuoteCaps.head(
        FileIo.read(Path.of(task.placement().worktreePath()).resolve(Artifact.PLAN.fileName()))
            .orElse("")
            .strip(),
        PLAN_CHARS);
  }

  /** Empty where the session's record could not be read. */
  public Optional<List<String>> humanSaid(TaskState task) {
    return roles
                .of(task)
                .transcript()
                .humanSaid(Path.of(task.placement().worktreePath()), Set.of(AgentWindows.NUDGE))
            instanceof Reading.Read<List<String>>(List<String> said)
        ? Optional.of(said)
        : Optional.empty();
  }
}
