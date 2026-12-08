package dev.jagt.orchestrator.service.presence;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.service.StateService;
import java.nio.file.Path;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Writes what a session's harness reported as a sign on the task. */
@Component
@RequiredArgsConstructor
public class SessionLedger {

  private final StateService stateService;
  private final Clock clock;

  public void record(
      String taskId, Generation readAt, @Nullable Path sessionLog, SessionSign sign) {
    if (sessionLog != null) {
      sign(taskId, readAt, new SessionSign.LogNamed(sessionLog.toString()));
    }
    sign(taskId, readAt, sign);
  }

  public void sign(String taskId, Generation readAt, SessionSign sign) {
    long now = clock.millis();
    stateService.reduce(taskId, (reducer, task) -> reducer.turns().signed(task, readAt, sign, now));
  }
}
