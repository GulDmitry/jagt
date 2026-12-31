package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.job.checker.rows.CheckerFlows;
import dev.jagt.orchestrator.job.checker.workspace.CheckerWorkspace;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import dev.jagt.orchestrator.protocol.read.RowStatusRead;
import dev.jagt.orchestrator.service.assistant.retry.PaidRead;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import lombok.RequiredArgsConstructor;

/**
 * An acceptance read held as a turn: open while the run reads, closed before what it found is acted
 * on.
 */
@RequiredArgsConstructor
public class CheckerReads {

  private final CheckerReader reader;
  private final TaskTurns turns;
  private final CheckerFlows flows;
  private final CheckerWorkspace workspace;

  public CheckedVerdict check(
      String taskId, String step, String digest, CheckerReader.Run run, int criteria) {
    turns.opened(taskId, step, digest, TaskStatus.DEPLOYED);
    try {
      Answer<AcceptanceVerdict> answer =
          PaidRead.untilWithoutViolations(
                  RetryPolicy.ROUND_READ,
                  run.role(),
                  Answer.unavailable(),
                  corrections -> reader.read(run.correcting(corrections)),
                  verdict -> RowStatusRead.violations(verdict, criteria))
              .map(verdict -> RowStatusRead.closed(verdict, criteria))
              .map(verdict -> flows.run(verdict, run.worktree(), verdict.flows()));
      return new CheckedVerdict(
          answer, answer.facts().isPresent() ? workspace.offer(taskId).orElse("") : "");
    } finally {
      turns.closed(taskId, run.role(), step, digest);
    }
  }

  public Answer<AcceptanceDecline> decline(
      String taskId, String step, String digest, CheckerReader.Run run) {
    turns.opened(taskId, step, digest, TaskStatus.DEPLOYED);
    try {
      return reader.reconsider(run);
    } finally {
      turns.closed(taskId, run.role(), step, digest);
    }
  }

  /**
   * An acceptance read's answer, and the cause the workspace of a read that answered could not be
   * offered with; blank where it could.
   */
  public record CheckedVerdict(Answer<AcceptanceVerdict> answer, String workspaceFailure) {}
}
