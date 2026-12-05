package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** A request whose checks no read could list past its budget: the stop quotes the reads' words. */
@Service
@RequiredArgsConstructor
public class HostReadEffect implements StepEffect {

  private final StateService state;

  @Override
  public ProgressStep step() {
    return new ProgressStep.HostRead();
  }

  @Override
  public void rerun(String taskId) {}

  @Override
  public void retry(String taskId) {}

  @Override
  public void restart(String taskId) {}

  @Override
  public String evidence(String taskId, TaskStop stop) {
    String causes =
        state.task(state.canonicalTaskId(taskId)).stream()
            .flatMap(task -> task.checks().checksUnread().stream())
            .map(ChecksUnread::cause)
            .map(cause -> cause.isEmpty() ? "the read gave no cause" : cause)
            .distinct()
            .collect(Collectors.joining("; "));
    return causes.isEmpty() ? stop.evidence() : stop.evidence() + ": " + causes;
  }
}
