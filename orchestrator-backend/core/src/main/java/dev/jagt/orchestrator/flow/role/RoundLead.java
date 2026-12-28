package dev.jagt.orchestrator.flow.role;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterRight;
import java.util.Set;

/** The right a read round leads to on a task, and the rights the human handed the Master there. */
public record RoundLead(MasterRight right, Set<String> handed) {

  public static final RoundLead SHIP = new RoundLead(MasterRight.SHIP, Set.of());

  public RoundLead {
    handed = Set.copyOf(handed);
  }

  public static RoundLead of(TaskState task) {
    MasterRight right =
        StageStatuses.holdsPlan(task.standing().status()) ? planRight(task) : MasterRight.SHIP;
    return new RoundLead(right, Set.copyOf(task.work().arbiterOrNone().handed()));
  }

  static MasterRight planRight(TaskState task) {
    return task.gate().planApproved() ? MasterRight.REPLAN : MasterRight.PLAN;
  }

  boolean keeps(Set<String> mine) {
    return mine.contains(right.id()) && !handed.contains(right.id());
  }
}
