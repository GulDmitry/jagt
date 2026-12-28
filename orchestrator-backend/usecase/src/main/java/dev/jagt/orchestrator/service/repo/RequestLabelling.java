package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.stop.RequestLabels;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Sets the labels a project's {@code requestLabels} names on a request at the events of its life. A
 * project naming none costs no call; a refusal is logged and never stops the work.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RequestLabelling {

  private final CodeHost host;
  private final ConfigService configService;

  /** Every request of {@code task} that holds one, its project's labels for this stop. */
  public void stopped(TaskState task, TaskStop stop) {
    for (TaskRepo repo : task.repos()) {
      if (repo.hasReviewRequest()) {
        set(
            Objects.requireNonNull(repo.project()),
            Objects.requireNonNull(repo.mrUrl()),
            RequestLabels.stopped(stop.trigger()));
      }
    }
  }

  /** The merged request of {@code project}, where no change was asked of the task. */
  public void merged(TaskState task, String project) {
    RoundTrail trail = task.round().trail();
    if (trail != null && !trail.askedNoChange()) {
      return;
    }
    task.repos().stream()
        .filter(repo -> project.equals(repo.project()) && repo.hasReviewRequest())
        .forEach(repo -> set(project, Objects.requireNonNull(repo.mrUrl()), RequestLabels.MERGED));
  }

  private void set(String project, String requestUrl, String event) {
    ProjectConfig configured = configService.load().projects().get(project);
    List<String> labels =
        configured == null ? List.of() : configured.host().writes().requestLabels().on(event);
    if (labels.isEmpty()) {
      return;
    }
    Answer<String> answer = host.labelRequest(project, requestUrl, labels);
    if (!answer.failure().isBlank()) {
      log.atWarn()
          .setMessage("request label refused")
          .addKeyValue("project", project)
          .addKeyValue("url", requestUrl)
          .addKeyValue("trigger", event)
          .addKeyValue("cause", answer.failure())
          .addKeyValue("effect", "request left without its labels")
          .log();
    }
  }
}
