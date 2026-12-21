package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.service.task.TaskFacts;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What a fresh session is given of the one it replaces, gathered without a model: the board's
 * facts, git's, the conversation's own last words. A session that kept no transcript carries all
 * but the conversation's words and path.
 */
@Component
@RequiredArgsConstructor
public class CarriedBlock {

  static final int MAX_GIT_LINES = 40;
  static final int MAX_CONVO_CHARS = 16_000;
  private static final String HEADING = "\n\n## Carried from the previous session\n\n";

  private final WorktreeDiffs changes;
  private final SessionRoles roles;

  /**
   * The instructions first, the block after them, the untaken round last of all under its own
   * heading, so a fresh session's read ends on the round it has to take. A block they already end
   * with is replaced, never doubled.
   */
  String after(String instructions, TaskState task) {
    String own = without(UntakenRound.without(task, instructions));
    Path worktree = Path.of(task.placement().worktreePath());
    StringBuilder carried =
        new StringBuilder(own)
            .append(HEADING)
            .append("### Where it stood\n")
            .append(TaskFacts.of(task).stripLeading())
            .append("\n\n### Git\n")
            .append(changes.history(task, MAX_GIT_LINES))
            .append('\n');
    AgentTranscript runtime = roles.of(task).transcript();
    runtime
        .conversationTail(worktree, MAX_CONVO_CHARS, Set.of(AgentWindows.NUDGE))
        .ifPresent(tail ->
            carried.append("### Its last words, newest last\n").append(tail).append("\n\n"));
    runtime
        .sessionLogOf(worktree)
        .ifPresent(log ->
            carried
                .append("### Whole transcript, to grep as a last resort\n")
                .append(log)
                .append('\n'));
    return UntakenRound.in(task, carried.toString());
  }

  static String without(String text) {
    int at = text.indexOf(HEADING);
    return at < 0 ? text : text.substring(0, at);
  }
}
