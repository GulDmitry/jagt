package dev.jagt.orchestrator.job.checker.wiring;

import dev.jagt.orchestrator.flow.view.TaskView.RoleResult;
import dev.jagt.orchestrator.job.checker.CheckerRecords;
import dev.jagt.orchestrator.service.role.RoleKit;
import dev.jagt.orchestrator.service.role.RoleKits;
import dev.jagt.orchestrator.service.task.RoleResults;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Each enabled checker's last check that ended on the deploy's tip: a check still waiting or ended
 * on a decline is no result, and a later deploy leaves none.
 */
@Component
@RequiredArgsConstructor
public class CheckerResults implements RoleResults {

  private static final Set<AcceptanceEnding> RESULTS =
      Set.of(
          AcceptanceEnding.PASSED,
          AcceptanceEnding.NOT_MET,
          AcceptanceEnding.UNPROVABLE,
          AcceptanceEnding.FAILED);

  private final RoleKits kits;
  private final CheckerLedgers ledgers;

  @Override
  public List<RoleResult> of(String taskId, TaskState task) {
    Deployment deployment = task.work().deployment();
    if (deployment == null || !deployment.live()) {
      return List.of();
    }
    return kits.all().stream()
        .filter(kit -> kit.definition().checking().jobs() && kit.settings().load().enabled())
        .flatMap(kit -> result(kit, taskId, deployment.tips()).stream())
        .toList();
  }

  private Optional<RoleResult> result(RoleKit kit, String taskId, String tips) {
    String role = kit.definition().id();
    return ledgers
        .records(role)
        .latest(taskId)
        .filter(record -> RESULTS.contains(record.ending()) && record.sha().equals(tips))
        .map(record -> result(role, record));
  }

  private static RoleResult result(String role, CheckerRecords.Entry record) {
    return new RoleResult(role, record.ending(), record.sha(), record.url(), record.at());
  }
}
