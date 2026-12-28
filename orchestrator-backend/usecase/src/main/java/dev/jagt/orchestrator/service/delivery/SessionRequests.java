package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Where the session ships, a hand-back naming no request is met by the request the host holds from
 * the task's branch; a pushed branch the host holds none from is refused, naming what is missing.
 */
@Component
@RequiredArgsConstructor
public class SessionRequests {

  private final StateService stateService;
  private final RequestsOwed owed;

  /**
   * A pushed branch with no request, or one the host could not be read for, is a {@link Refusal}.
   */
  public AgentStatusMessage linked(AgentStatusMessage said, String taskId) {
    TaskStatus claimed = said.parsedStatus();
    Optional<TaskState> found = stateService.task(taskId);
    if (claimed == null || found.isEmpty() || !namesNoRequest(said, claimed)) {
      return said;
    }
    Map<String, String> links = new LinkedHashMap<>(said.request().reviewRequests());
    Map<String, Reading<String>> read = owed.read(found.get(), taskId, links.keySet());
    read.forEach((project, reading) -> {
      if (reading instanceof Reading.Read<String>(String url) && !url.isBlank()) {
        links.put(project, url);
      } else if (owed.owes(claimed)) {
        throw refusal(project, taskId, reading);
      }
    });
    return links.equals(said.request().reviewRequests())
        ? said
        : said.withRequest(said.request().withReviewRequests(links));
  }

  private boolean namesNoRequest(AgentStatusMessage said, TaskStatus claimed) {
    return said.request().reviewRequestUrl() == null
        && (owed.owes(claimed) || StageStatuses.pollingCi(claimed));
  }

  private static Refusal refusal(String project, String branch, Reading<String> reading) {
    String pushed =
        "jagt refuses this report: branch "
            + branch
            + " of "
            + project
            + " is pushed, but no request is recorded";
    return Refusal.byState(
        reading instanceof Reading.Read<String>
            ? pushed
                + " and the host holds none open from it."
                + " Open the request, then report its address in reviewRequestUrl."
            : pushed
                + " and the host could not be read ("
                + reading.words()
                + "). Report again once the host answers, or report the request's address in"
                + " reviewRequestUrl.");
  }
}
