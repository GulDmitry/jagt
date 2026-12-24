package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.service.HandBack;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** A task's round and the move its stored facts leave, as the jobs that watch moves read them. */
@Service
@RequiredArgsConstructor
class YourMoves {

  private final HandBack handBack;
  private final FlowRules rules;

  RoundState round(TaskState task) {
    return handBack.round(task);
  }

  Move of(TaskState task, RoundState round) {
    Facts projected = Facts.projected(task);
    return Move.forTask(
        rules,
        task.standing().status(),
        projected.withDelivery(projected.delivery().withShippedNoRequest(round.requestless())),
        round,
        false);
  }
}
