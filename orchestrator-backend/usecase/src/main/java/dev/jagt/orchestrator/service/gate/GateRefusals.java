package dev.jagt.orchestrator.service.gate;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.service.plan.PlanFirst;
import dev.jagt.orchestrator.service.worktree.change.ProtectedPaths;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.Remote;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** The verdicts on a tool call, each refusal recorded on the task it refused. */
@Service
@Slf4j
@RequiredArgsConstructor
public class GateRefusals {

  private final StateService stateService;
  private final ToolGate toolGate;
  private final ProtectedPaths protectedPaths;
  private final ShipModes shipModes;

  public Optional<String> shell(
      @Nullable String command, @Nullable String taskBranch, int port, Remote remote) {
    return shippedByJagt(taskBranch)
        .flatMap(_ -> toolGate.jagtShipRefusal(command))
        .or(() -> toolGate.refusal(command, taskBranch, port, remote))
        .map(reason -> {
          stateService.reduce(
              Objects.requireNonNull(taskBranch),
              (reducer, task) -> reducer.books().refused(task, RefusalKind.SESSION_LINE, 1));
          log.atInfo().setMessage("session line refused").addKeyValue("task", taskBranch).log();
          return reason;
        });
  }

  private Optional<TaskState> shippedByJagt(@Nullable String taskBranch) {
    return taskBranch == null
        ? Optional.empty()
        : stateService.task(taskBranch).filter(shipModes::jagtShipsAll);
  }

  public Optional<String> write(String taskId, TaskState owner, @Nullable String file) {
    return PlanFirst.refusal(owner, file)
        .map(reason ->
            refuseWrite(taskId, file, reason, RefusalKind.PLAN_FIRST, "plan not approved"))
        .or(() ->
            protectedPaths
                .refusal(owner, file)
                .map(reason ->
                    refuseWrite(
                        taskId, file, reason, RefusalKind.PROTECTED_PATH, "path protected")));
  }

  /** The calls of a read made for {@code taskId} that the read gate refused; none is no write. */
  public void readGate(String taskId, int refused) {
    if (refused > 0) {
      stateService.reduce(
          stateService.canonicalTaskId(taskId),
          (reducer, task) -> reducer.books().refused(task, RefusalKind.READ_GATE, refused));
      log.atInfo()
          .setMessage("read calls refused")
          .addKeyValue("task", taskId)
          .addKeyValue("refused", refused)
          .log();
    }
  }

  private String refuseWrite(
      String taskId, @Nullable String file, String reason, RefusalKind kind, String cause) {
    stateService.reduce(taskId, (reducer, task) -> reducer.books().refused(task, kind, 1));
    log.atInfo()
        .setMessage("write refused")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", cause)
        .addKeyValue("file", file)
        .log();
    return reason;
  }
}
