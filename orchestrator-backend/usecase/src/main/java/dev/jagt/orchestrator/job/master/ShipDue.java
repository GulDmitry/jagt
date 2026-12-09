package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.service.UnansweredFindings;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A ship worth pressing unasked: a request still open, something new to ship, and one more ship
 * trips no loop stop. Content the last ship was pressed on is not new, whatever git still counts as
 * uncommitted. A ship the pre-ship read or the reply blocks still hold is not pressed: the press
 * would be refused.
 */
@Component
@RequiredArgsConstructor
class ShipDue {

  private final ReviewDrafts drafts;
  private final TaskStops stops;
  private final ShipContent content;
  private final UnansweredFindings findings;
  private final UnknownAuthors authors;

  boolean due(String taskId, TaskState task) {
    authors.relabel(taskId, task);
    return openToShip(task)
        && hasContent(task)
        && findings.awaiting(taskId).isEmpty()
        && stops.mayShip(taskId);
  }

  private boolean openToShip(TaskState task) {
    return !task.placement().requestsMerged()
        && !drafts.heldForHuman(task)
        && !shippedAsItStands(task);
  }

  private boolean hasContent(TaskState task) {
    return content.anythingNew(task) || drafts.drafted(task);
  }

  private boolean shippedAsItStands(TaskState task) {
    return content
        .of(task)
        .filter(shipped -> task.work().turnOrNone().marked(TurnMarks.PRESSED_SHIP, shipped))
        .isPresent();
  }
}
