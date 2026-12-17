package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.regionEdge;
import static dev.jagt.orchestrator.flow.ChartRegions.takes;
import static dev.jagt.orchestrator.flow.RegionIds.APPROVAL;
import static dev.jagt.orchestrator.flow.RegionIds.CHECKS;
import static dev.jagt.orchestrator.flow.RegionIds.INFRA;

import dev.jagt.orchestrator.flow.deploy.ApprovalPhase;
import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.statechart.StatechartBuilder;
import java.util.EnumSet;

/** The regions of what a read said of a task's request: checks, approval and infra. */
final class CheckRegions {

  private static final TaskEffect RESETS_CHECKS = new TaskEffect.ResetsChecks();

  private static final TaskEffect RESETS_APPROVAL = new TaskEffect.ResetsApproval();

  private static final TaskEffect RESETS_INFRA = new TaskEffect.ResetsInfra();

  private static final TaskEffect DISARMS_INFRA = new TaskEffect.DisarmsInfra();

  private static final TaskEffect CLEARS_ALL_INFRA = new TaskEffect.ClearsInfra(true);

  private static final TaskEffect CLEARS_ONE_INFRA = new TaskEffect.ClearsInfra(false);

  private CheckRegions() {}

  static void checks(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(CHECKS, ChecksPhase.NONE);
    for (ChecksPhase from : ChecksPhase.values()) {
      regionEdge(
          chart,
          CHECKS,
          from,
          "read on the head",
          takes(
              HostMove.ChecksRead.class,
              move -> move instanceof HostMove.ChecksRead read && read.onHead()),
          CheckRegions::readsChecks,
          ChecksPhase.READ);
      regionEdge(
          chart,
          CHECKS,
          from,
          "read on another head",
          takes(
              HostMove.ChecksRead.class,
              move -> move instanceof HostMove.ChecksRead read && !read.onHead()),
          CheckRegions::readsChecks,
          ChecksPhase.STALE);
      regionEdge(
          chart,
          CHECKS,
          from,
          "unread",
          takes(HostMove.ChecksUnread.class, HostMove.ChecksUnread.class::isInstance),
          CheckRegions::failsToReadChecks,
          ChecksPhase.UNREAD);
    }
    for (ChecksPhase from : ChecksPhase.values()) {
      regionEdge(
          chart,
          CHECKS,
          from,
          "a new round",
          takes(HostMove.RequestLinked.class, ChartRegions::beginsRound),
          _ -> RESETS_CHECKS,
          ChecksPhase.NONE);
    }
    for (ChecksPhase from : EnumSet.of(ChecksPhase.NONE, ChecksPhase.UNREAD)) {
      regionEdge(
          chart,
          CHECKS,
          from,
          "head seen",
          takes(HostMove.HeadSeen.class, HostMove.HeadSeen.class::isInstance),
          CheckRegions::seesHead,
          from);
    }
    for (ChecksPhase from : EnumSet.of(ChecksPhase.READ, ChecksPhase.STALE)) {
      regionEdge(
          chart,
          CHECKS,
          from,
          "head seen, reads of another",
          takes(
              HostMove.HeadSeen.class,
              move -> move instanceof HostMove.HeadSeen seen && seen.staleReads()),
          CheckRegions::seesHead,
          ChecksPhase.STALE);
      regionEdge(
          chart,
          CHECKS,
          from,
          "head seen, reads of it",
          takes(
              HostMove.HeadSeen.class,
              move -> move instanceof HostMove.HeadSeen seen && !seen.staleReads()),
          CheckRegions::seesHead,
          ChecksPhase.READ);
    }
  }

  static void approvals(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(APPROVAL, ApprovalPhase.UNREAD);
    for (ApprovalPhase from : ApprovalPhase.values()) {
      regionEdge(
          chart,
          APPROVAL,
          from,
          "a new round",
          takes(HostMove.RequestLinked.class, ChartRegions::beginsRound),
          _ -> RESETS_APPROVAL,
          ApprovalPhase.UNREAD);
      regionEdge(
          chart,
          APPROVAL,
          from,
          "approved",
          takes(
              HostMove.ApprovalRead.class,
              move -> move instanceof HostMove.ApprovalRead read && read.approved()),
          CheckRegions::readsApproval,
          ApprovalPhase.APPROVED);
      regionEdge(
          chart,
          APPROVAL,
          from,
          "withheld",
          takes(
              HostMove.ApprovalRead.class,
              move -> move instanceof HostMove.ApprovalRead read && !read.approved()),
          CheckRegions::readsApproval,
          ApprovalPhase.WITHHELD);
    }
  }

  static void infras(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(INFRA, InfraPhase.NONE);
    for (InfraPhase from : InfraPhase.values()) {
      regionEdge(
          chart,
          INFRA,
          from,
          "a new round",
          takes(HostMove.RequestLinked.class, ChartRegions::beginsRound),
          _ -> RESETS_INFRA,
          InfraPhase.NONE);
      regionEdge(
          chart,
          INFRA,
          from,
          "armed",
          takes(HostMove.InfraArmed.class, HostMove.InfraArmed.class::isInstance),
          CheckRegions::armsInfra,
          InfraPhase.ARMED);
      regionEdge(
          chart,
          INFRA,
          from,
          "cleared with the sent",
          takes(
              HostMove.InfraCleared.class,
              move -> move instanceof HostMove.InfraCleared clear && clear.all()),
          _ -> CLEARS_ALL_INFRA,
          InfraPhase.NONE);
      if (from != InfraPhase.ARMED) {
        regionEdge(
            chart,
            INFRA,
            from,
            "sent one cleared",
            takes(
                HostMove.InfraCleared.class,
                move -> move instanceof HostMove.InfraCleared clear && !clear.all()),
            _ -> CLEARS_ONE_INFRA,
            from);
      }
      regionEdge(
          chart,
          INFRA,
          from,
          "sent",
          takes(
              HostMove.InfraSent.class,
              move ->
                  move instanceof HostMove.InfraSent sent
                      && sent.retry().attempt() < sent.retry().of()),
          CheckRegions::sendsInfra,
          InfraPhase.SENT);
      regionEdge(
          chart,
          INFRA,
          from,
          "last wait sent",
          takes(
              HostMove.InfraSent.class,
              move ->
                  move instanceof HostMove.InfraSent sent
                      && sent.retry().attempt() >= sent.retry().of()),
          CheckRegions::sendsInfra,
          InfraPhase.SPENT);
    }
    for (InfraPhase unarmed : EnumSet.of(InfraPhase.NONE, InfraPhase.SENT, InfraPhase.SPENT)) {
      regionEdge(
          chart,
          INFRA,
          InfraPhase.ARMED,
          "armed one cleared, " + unarmed + " remains",
          takes(
              HostMove.InfraCleared.class,
              move ->
                  move instanceof HostMove.InfraCleared clear
                      && !clear.all()
                      && clear.unarmed() == unarmed),
          _ -> CLEARS_ONE_INFRA,
          unarmed);
      regionEdge(
          chart,
          INFRA,
          InfraPhase.ARMED,
          "head moved, " + unarmed + " remains",
          takes(
              HostMove.HeadSeen.class,
              move ->
                  move instanceof HostMove.HeadSeen seen
                      && seen.moved()
                      && seen.unarmed() == unarmed),
          _ -> DISARMS_INFRA,
          unarmed);
    }
  }

  private static TaskEffect failsToReadChecks(TaskMove move) {
    return new TaskEffect.FailsToReadChecks(((HostMove.ChecksUnread) move).read());
  }

  private static TaskEffect readsChecks(TaskMove move) {
    return new TaskEffect.ReadsChecks(
        ((HostMove.ChecksRead) move).hostStatus(), ((HostMove.ChecksRead) move).tip());
  }

  private static TaskEffect seesHead(TaskMove move) {
    return new TaskEffect.SeesHead(((HostMove.HeadSeen) move).tip());
  }

  private static TaskEffect readsApproval(TaskMove move) {
    return new TaskEffect.ReadsApproval(((HostMove.ApprovalRead) move).approved());
  }

  private static TaskEffect armsInfra(TaskMove move) {
    return new TaskEffect.ArmsInfra(((HostMove.InfraArmed) move).retry());
  }

  private static TaskEffect sendsInfra(TaskMove move) {
    return new TaskEffect.SendsInfra(((HostMove.InfraSent) move).retry());
  }
}
