package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Which task owes a request jagt has not recorded, and which of its projects the host is asked
 * about: a pushed branch of a project jagt does not ship, that no report names.
 */
@Component
@RequiredArgsConstructor
public class RequestsOwed {

  private final BranchRequests requests;
  private final ShipModes modes;

  /** A task at {@code status} owes the request of each pushed branch. */
  public boolean owes(TaskStatus status) {
    return StageStatuses.awaitsReview(status) || StageStatuses.shipping(status);
  }

  /** The host's answer for each project that owes a request, by project, {@code named} aside. */
  public Map<String, Reading<String>> read(TaskState task, String branch, Set<String> named) {
    return requests.unrecorded(
        task,
        branch,
        project ->
            named.contains(project)
                || modes.jagtShips(project)
                || task.placement().repo(project).filter(requests::pushed).isEmpty());
  }
}
