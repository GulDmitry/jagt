package dev.jagt.orchestrator.service.relay;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.service.task.TaskFacts;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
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
   * heading, so a fresh session's read ends on the round it has to take.
   */
  String after(String own, TaskState task) {
    Path worktree = Path.of(task.placement().worktreePath());
    StringBuilder carried =
        new StringBuilder(UntakenRound.without(task, own))
            .append(HEADING)
            .append("### Where it stood\n")
            .append(TaskFacts.of(task).stripLeading())
            .append("\n\n### Git\n")
            .append(changes.history(task, MAX_GIT_LINES))
            .append('\n');
    AgentTranscript runtime = roles.of(task).transcript();
    if (runtime.conversationTail(worktree, MAX_CONVO_CHARS, Set.of(AgentWindows.NUDGE))
        instanceof Reading.Read<String>(String tail)) {
      carried.append("### Its last words, newest last\n").append(tail).append("\n\n");
    }
    if (runtime.sessionLogOf(worktree) instanceof Reading.Read<Path>(Path log)) {
      carried.append("### Whole transcript, to grep as a last resort\n").append(log).append('\n');
    }
    return UntakenRound.in(task, carried.toString());
  }
}
