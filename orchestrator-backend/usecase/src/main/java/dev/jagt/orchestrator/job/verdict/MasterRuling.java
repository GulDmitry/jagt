package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.master.MasterReaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Routes a verdict's reaction to the executor of its plan or of its round. */
@Service
@RequiredArgsConstructor
public class MasterRuling {

  private final MasterVerdicts verdicts;
  private final MasterPlanVerdicts plans;

  /** Whether the verdict moved anything, and how the records it kept were written. */
  public Acted act(
      String taskId, TaskState task, MasterVerdict verdict, ConfigFile.ArbiterConfig config) {
    Reaction reaction = MasterReaction.react(task, verdict.kind(), config, false);
    return plansOf(reaction)
        ? plans.holds(taskId, task, verdict, config)
        : verdicts.act(taskId, task, verdict, config);
  }

  private static boolean plansOf(Reaction reaction) {
    return switch (reaction) {
      case Reaction.Press press -> press.verb() == Reaction.Verb.APPROVE_PLAN;
      case Reaction.LeaveToHuman left -> left.cause() == MasterReaction.Cause.PLAN_KEPT;
      case Reaction.Wait _, Reaction.Return _, Reaction.Ask _, Reaction.StopUnowned _ -> false;
      case null -> throw new IllegalStateException("no reaction to the verdict");
    };
  }
}
