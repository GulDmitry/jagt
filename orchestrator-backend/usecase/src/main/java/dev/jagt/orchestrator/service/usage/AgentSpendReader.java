package dev.jagt.orchestrator.service.usage;

import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.SessionLog;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.CliDrivers;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * What a sub-agent's own session cost, booked to its task. Reading is bounded and repeatable: at
 * most one window per report, from the mark that log carries, and the mark is checked again inside
 * the write, so two reports arriving together book the window once.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AgentSpendReader {

  private final StateService stateService;
  private final SessionLog sessionLog;
  private final CliDrivers drivers;

  /** The log reader of the CLI the task's session runs in. */
  private SessionLog logOf(String taskId) {
    return stateService
        .task(taskId)
        .map(task -> task.work().session().cli())
        .flatMap(cli -> drivers.of(cli))
        .map(CliDriver::log)
        .orElse(sessionLog);
  }

  /**
   * Best-effort: a log that is gone, unreadable or in another shape costs a number, never a report.
   */
  public void charge(String taskId, Path log) {
    String name = log.toAbsolutePath().normalize().toString();
    long from =
        stateService
            .task(taskId)
            .map(task -> task.gate().agentSpendOrNone().markFor(name))
            .orElse(0L);
    // The mark is checked again inside the write: two reports arriving together book the
    // window once.
    LogSpend.since(logOf(taskId), log, from)
        .ifPresent(advance ->
            stateService.updateTask(
                taskId,
                task -> {
                  AgentSpend counted = task.gate().agentSpendOrNone();
                  return counted.markFor(name) == from
                      ? task.withGate(g ->
                          g.withAgentSpend(counted.plus(advance.usage(), name, advance.mark())))
                      : task;
                }));
  }
}
