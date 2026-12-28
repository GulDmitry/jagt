package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.session.HumanWaits;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import java.util.Objects;
import java.util.stream.Stream;

/** One in-place write effect applied onto the task it lands on. */
final class WrittenEffects {

  private WrittenEffects() {}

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

  private static TaskState booked(TaskState task, Bookkeeping move) {
    return switch (move) {
      case null -> throw new IllegalArgumentException("move");
      case Bookkeeping.Marked marked ->
          task.withWork(w -> w.withMark(marked.step(), marked.value()));
      case Bookkeeping.Unmarked unmarked -> task.withWork(w -> w.withoutMark(unmarked.step()));
      case Bookkeeping.ShipTreeKept kept ->
          task.withStanding(s -> s.withLastShipTree(kept.digest()));
      case Bookkeeping.Refused refused ->
          task.withGate(g -> g.refused(refused.kind(), refused.times()));
      case Bookkeeping.UsageCharged charged ->
          task.withGate(g -> g.withUsageAdded(charged.usage()));
      case Bookkeeping.SpendCounted counted -> spent(task, counted);
      case Bookkeeping.WaitsNoted noted ->
          HumanWaits.noted(task, noted.holder(), noted.judged(), noted.now());
      case Bookkeeping.UnreadNoted noted ->
          task.withRound(r -> r.withTrail(r.trailOrNone().withUnread(noted.cause())));
      case Bookkeeping.UnreadCleared _ -> unreadCleared(task);
      case Bookkeeping.FreshStartsSet set ->
          task.withWork(w -> w.withFreshStarts(set.count(), set.at()));
      case Bookkeeping.PartsSet set -> task.withGate(g -> g.withParts(set.parts()));
      case Bookkeeping.StopOwed owed -> task.withStanding(s -> s.withOwedStop(owed.stop()));
      case Bookkeeping.BaseBranchSet set -> task.withTicket(t -> t.withBaseBranch(set.branch()));
      case Bookkeeping.ProbesRecorded probes -> task.withGate(g -> g.withProbes(probes.probes()));
      case Bookkeeping.UnverifiedAdded added ->
          task.withChecks(c ->
              c.withUnverified(
                  Stream.concat(c.unverified().stream(), added.names().stream())
                      .distinct()
                      .toList()));
      case Bookkeeping.TrackerPostKept kept -> task.withTicket(t -> t.withPost(kept.post()));
      case Bookkeeping.TrackerPostMoved moved ->
          task.withTicket(t -> t.withPostState(moved.event(), moved.state()));
      case Bookkeeping.WithholdingSet set ->
          task.withTicket(t -> t.withWithheld(set.action(), set.withheld()));
      case Bookkeeping.ShelfSet set -> task.withTicket(t -> t.withShelved(set.on()));
      case Bookkeeping.PolledAt polled -> task.withRound(r -> r.withLastPolledAt(polled.at()));
      case Bookkeeping.InstructionAdded added ->
          task.withInstructions(i -> i.added(added.text(), added.placement(), added.at()));
      case Bookkeeping.InstructionsRead read -> task.withInstructions(i -> i.told(read.at()));
      case Bookkeeping.DeliveryDue due ->
          task.withRound(r ->
              r.withTold(
                  task.round()
                      .toldOrNone()
                      .withDue(due.pointId(), due.channel(), due.key(), due.since())));
      case Bookkeeping.DeliverySettled settled ->
          task.withRound(r ->
              r.withTold(
                  task.round()
                      .toldOrNone()
                      .withSettled(settled.pointId(), settled.channel(), settled.key())));
    };
  }

  private static TaskState unreadCleared(TaskState task) {
    return task.round().trailOrNone().unread().isEmpty()
        ? task
        : task.withRound(r -> r.withTrail(r.trailOrNone().withoutUnread()));
  }

  private static TaskState spent(TaskState task, Bookkeeping.SpendCounted counted) {
    AgentSpend before = task.gate().agentSpendOrNone();
    return before.markFor(counted.log()) == counted.from()
        ? task.withGate(
            g -> g.withAgentSpend(before.plus(counted.usage(), counted.log(), counted.mark())))
        : task;
  }
}
