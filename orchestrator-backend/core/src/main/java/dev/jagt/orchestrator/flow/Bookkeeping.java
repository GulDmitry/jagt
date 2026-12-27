package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.instruction.Instruction;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerPost;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;

/** What jagt keeps on a task about its own work: no region stands on it, no edge takes it. */
public sealed interface Bookkeeping extends TaskMove {

  /** {@code value} kept under the step {@code step}. */
  record Marked(String step, String value) implements Bookkeeping {}

  /** The mark of {@code step} taken out. */
  record Unmarked(String step) implements Bookkeeping {}

  /** The digest of the tree the last ship pressed on. */
  record ShipTreeKept(String digest) implements Bookkeeping {}

  /** A tool call refused {@code times} times, for {@code kind}. */
  record Refused(RefusalKind kind, int times) implements Bookkeeping {}

  /** Tokens an assistant call spent for the task. */
  record UsageCharged(TokenUsage usage) implements Bookkeeping {}

  /** What the session log {@code log} spent past {@code from}, counted once. */
  record SpendCounted(String log, long from, TokenUsage usage, long mark) implements Bookkeeping {}

  /** The human waits brought in line with {@code holder}, read at {@code now}. */
  record WaitsNoted(Turn.Holder holder, boolean judged, long now) implements Bookkeeping {}

  /** A review round read unread for {@code cause}, added to the trail. */
  record UnreadNoted(Observation.Cause cause) implements Bookkeeping {}

  /** The unread reads of the round, once a read has come whole. */
  record UnreadCleared() implements Bookkeeping {}

  /** The count of fresh starts, and when the last one was taken. */
  record FreshStartsSet(int count, long at) implements Bookkeeping {}

  /** The parts of the plan, each with its progress, as they now stand. */
  record PartsSet(List<PartRun> parts) implements Bookkeeping {}

  /** A stop the task owes, written once the stop itself can be. */
  record StopOwed(TaskStop stop) implements Bookkeeping {}

  /** The branch the task's ship targets. */
  record BaseBranchSet(String branch) implements Bookkeeping {}

  /** What the probes of the gate found. */
  record ProbesRecorded(List<Probe> probes) implements Bookkeeping {}

  /** Names the checks could not verify, added to those already kept. */
  record UnverifiedAdded(List<String> names) implements Bookkeeping {}

  /** The write of a tracker event, kept once per event. */
  record TrackerPostKept(TrackerPost post) implements Bookkeeping {}

  /** The post of {@code event} moved on to {@code state}. */
  record TrackerPostMoved(TrackerEvent event, TrackerPost.State state) implements Bookkeeping {}

  /** The human withholds, or releases, the verb {@code action} on the task. */
  record WithholdingSet(String action, boolean withheld) implements Bookkeeping {}

  /** The task set on the shelf by hand, or taken back. */
  record ShelfSet(boolean on) implements Bookkeeping {}

  /** When the round was last polled. */
  record PolledAt(long at) implements Bookkeeping {}

  /** An instruction given to the session, written {@code at}. */
  record InstructionAdded(String text, Instruction.Placement placement, long at)
      implements Bookkeeping {}

  /**
   * The delivery of {@code pointId} for {@code key} to {@code channel}, owed since {@code since}.
   */
  record DeliveryDue(String pointId, String channel, String key, long since)
      implements Bookkeeping {}

  /** The delivery of {@code pointId} for {@code key} to {@code channel}, answered. */
  record DeliverySettled(String pointId, String channel, String key) implements Bookkeeping {}

  /** The session was told, {@code at}, to read what was written. */
  record InstructionsRead(long at) implements Bookkeeping {}
}
