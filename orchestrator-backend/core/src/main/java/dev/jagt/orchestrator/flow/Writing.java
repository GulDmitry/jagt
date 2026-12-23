package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.session.HumanWaits;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import java.util.Objects;
import java.util.stream.Stream;

/** One in-place write effect applied onto the task it lands on. */
final class Writing {

  private Writing() {}

  static TaskState apply(TaskState task, TaskEffect.Written effect) {
    return switch (effect) {
      case null -> throw new IllegalArgumentException("effect");
      case TaskEffect.Written.WritesStopRead stopRead ->
          task.withWork(w ->
              w.withStop(Objects.requireNonNull(task.work().stop()).withRead(stopRead.read())));
      case TaskEffect.Written.Tells tells ->
          task.withRound(
              r -> r.withTold(task.round().toldOrNone().with(tells.kind(), tells.key())));
      case TaskEffect.Written.TellsPoint tells ->
          task.withRound(
              r -> r.withTold(task.round().toldOrNone().withPoint(tells.pointId(), tells.key())));
      case TaskEffect.Written.Untells untells ->
          task.withRound(r ->
              r.withTold(
                  task.round()
                      .toldOrNone()
                      .without(untells.kinds().toArray(ToldOnce.Kind[]::new))));
      case TaskEffect.Written.CountsThreads counts ->
          task.withChecks(c -> c.withUnresolvedThreads(counts.unresolved()));
      case TaskEffect.Written.PutsHolderFirst _ ->
          task.toBuilder().repos(task.placement().holderFirst()).build();
      case TaskEffect.Written.NarrowsTrust narrows ->
          task.withGate(g ->
              g.withGitTrust(
                  Objects.requireNonNull(task.gate().gitTrust()).excluding(narrows.entries())));
      case TaskEffect.Written.Books books -> booked(task, books.move());
    };
  }

  private static TaskState booked(TaskState task, TaskMove.Bookkeeping move) {
    return switch (move) {
      case null -> throw new IllegalArgumentException("move");
      case TaskMove.Marked marked -> task.withWork(w -> w.withMark(marked.step(), marked.value()));
      case TaskMove.Unmarked unmarked -> task.withWork(w -> w.withoutMark(unmarked.step()));
      case TaskMove.ShipTreeKept kept -> task.withStanding(s -> s.withLastShipTree(kept.digest()));
      case TaskMove.Refused refused ->
          task.withGate(g -> g.refused(refused.kind(), refused.times()));
      case TaskMove.UsageCharged charged -> task.withGate(g -> g.withUsageAdded(charged.usage()));
      case TaskMove.SpendCounted counted -> spent(task, counted);
      case TaskMove.WaitsNoted noted ->
          HumanWaits.noted(task, noted.holder(), noted.judged(), noted.now());
      case TaskMove.UnreadNoted noted ->
          task.withRound(r -> r.withTrail(r.trailOrNone().withUnread(noted.cause())));
      case TaskMove.UnreadCleared _ -> unreadCleared(task);
      case TaskMove.FreshStartsSet set ->
          task.withWork(w -> w.withFreshStarts(set.count(), set.at()));
      case TaskMove.StopOwed owed -> task.withStanding(s -> s.withOwedStop(owed.stop()));
      case TaskMove.BaseBranchSet set -> task.withTicket(t -> t.withBaseBranch(set.branch()));
      case TaskMove.ProbesRecorded probes -> task.withGate(g -> g.withProbes(probes.probes()));
      case TaskMove.UnverifiedAdded added ->
          task.withChecks(c ->
              c.withUnverified(
                  Stream.concat(c.unverified().stream(), added.names().stream())
                      .distinct()
                      .toList()));
      case TaskMove.PolledAt polled -> task.withRound(r -> r.withLastPolledAt(polled.at()));
    };
  }

  private static TaskState unreadCleared(TaskState task) {
    return task.round().trailOrNone().unread().isEmpty()
        ? task
        : task.withRound(r -> r.withTrail(r.trailOrNone().withoutUnread()));
  }

  private static TaskState spent(TaskState task, TaskMove.SpendCounted counted) {
    AgentSpend before = task.gate().agentSpendOrNone();
    return before.markFor(counted.log()) == counted.from()
        ? task.withGate(
            g -> g.withAgentSpend(before.plus(counted.usage(), counted.log(), counted.mark())))
        : task;
  }
}
