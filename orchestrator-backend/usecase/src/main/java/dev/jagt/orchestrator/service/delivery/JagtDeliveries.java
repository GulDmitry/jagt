package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Where a project ships by jagt, a session's hand-back to CI polling is met by jagt's own push and
 * request: the message leaves carrying the links, so the report lands as if the session opened
 * them. A report owing a verification run pushes nothing and waits at VERIFYING.
 */
@Component
@RequiredArgsConstructor
public class JagtDeliveries {

  private final StateService stateService;
  private final PushClearance clearance;
  private final BranchPublication publication;
  private final CodeHost host;
  private final RequestTexts texts;

  /** A push or a request the host refuses is an {@link IllegalArgumentException} with its cause. */
  public AgentStatusMessage delivered(AgentStatusMessage said, String taskId) {
    Optional<TaskState> found = stateService.task(taskId);
    if (found.isEmpty() || !StageStatuses.pollingCi(said.parsedStatus())) {
      return said;
    }
    TaskState task = found.get();
    Map<String, String> links = new LinkedHashMap<>(said.request().reviewRequests());
    for (TaskRepo repo : task.repos()) {
      String project = Objects.requireNonNull(repo.project());
      String worktree = Objects.requireNonNull(repo.worktreePath());
      if (clearance.jagtPushes(task, project) && publication.carries(task, repo)) {
        links.put(project, opened(task, taskId, project, worktree));
      }
    }
    return links.equals(said.request().reviewRequests())
        ? said
        : said.withRequest(new AgentStatusMessage.Request(null, links));
  }

  private String opened(TaskState task, String taskId, String project, String worktreePath) {
    String remoteUrl = publication.publish(project, worktreePath, taskId);
    var answer =
        host.openRequest(project, remoteUrl, texts.draft(task, taskId, project, worktreePath));
    return answer
        .facts()
        .filter(url -> !url.isBlank())
        .orElseThrow(() ->
            new IllegalArgumentException(
                "ship.by jagt: no request for "
                    + project
                    + ": "
                    + (answer.failure().isBlank() ? "the host opens none" : answer.failure())));
  }
}
