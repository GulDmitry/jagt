package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.service.UnansweredFindings;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Why a ship is not worth pressing unasked, or empty when it is: a request still open, something
 * new to ship, and one more ship trips no loop stop. Content the last ship was pressed on is not
 * new, whatever git still counts as uncommitted. A ship the pre-ship read or the reply blocks still
 * hold is not pressed: the press would be refused.
 */
@Component
@RequiredArgsConstructor
class ShipDue {

  private final ReviewDrafts drafts;
  private final TaskStops stops;
  private final ShipContent content;
  private final UnansweredFindings findings;
  private final UnknownAuthors authors;

  Optional<ShipResult> notDueBecause(String taskId, TaskState task) {
    authors.relabel(taskId, task);
    if (task.placement().requestsMerged()) {
      return Optional.of(ShipResult.MERGED);
    }
    if (drafts.heldForHuman(task)) {
      return Optional.of(ShipResult.DRAFTS_HELD);
    }
    if (!findings.awaiting(taskId).isEmpty()) {
      return Optional.of(ShipResult.FINDINGS_AWAITING);
    }
    if (shippedAsItStands(task) || !hasContent(task)) {
      return Optional.of(ShipResult.HOLDS_EVERYTHING);
    }
    return stops.mayShip(taskId) ? Optional.empty() : Optional.of(ShipResult.LOOP_STOPPED);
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
