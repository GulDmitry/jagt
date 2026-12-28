package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.VerificationOwed;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Whose push a task's branch takes now, and whether any may leave before verification passed. */
@Component
@RequiredArgsConstructor
public class PushClearance {

  private final ShipModes modes;
  private final ConfigService configService;
  private final ReportRules rules;

  /** Why the session may not push now, or empty when it may. */
  public Optional<PushHold> sessionHold(TaskState task) {
    if (modes.jagtShipsAll(task)) {
      return Optional.of(PushHold.JAGT_SHIPS);
    }
    return awaitsVerification(task) ? Optional.of(PushHold.UNVERIFIED) : Optional.empty();
  }

  /** The project ships by jagt and the task owes no verification run before the push. */
  public boolean jagtPushes(TaskState task, String project) {
    return modes.jagtShips(project) && !awaitsVerification(task);
  }

  private boolean awaitsVerification(TaskState task) {
    return rules.pushOwesVerification(
        task.standing().status(), VerificationOwed.owed(task, configService.load().projects()));
  }
}
