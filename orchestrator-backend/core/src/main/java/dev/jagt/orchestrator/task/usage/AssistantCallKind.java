package dev.jagt.orchestrator.task.usage;

import java.util.Map;
import java.util.OptionalInt;
import lombok.RequiredArgsConstructor;

/**
 * What a metered model call was FOR, so the once-per-task reads can be told apart from the poll
 * that repeats up to hourly.
 */
@RequiredArgsConstructor
public enum AssistantCallKind {

  /** Reading the work item behind `do` — once per task. */
  TICKET_READ("ticket read"),
  /** Copying the ticket text a Master review quotes — once per task. */
  TICKET_TEXT("ticket text"),
  /** Reading a merge request to `resume` it — rare. */
  MR_READ("merge-request read"),
  /** One review round: the manual `sweep` and every auto-review poll. */
  REVIEW_SWEEP("review sweep"),
  /** Free text mapped to a command (the palette / an unknown console line). */
  COMMAND_MAP("command mapping"),
  /** Listing the items a tracker says are ready to be worked on — one call per intake poll. */
  INTAKE("intake search"),
  /** Which repository an item belongs in, asked only where its labels did not say. */
  ROUTE("project routing"),
  /** One role's reading of a round handed back to the Master. */
  MASTER_REVIEW("master review"),
  /** The Master's reading of a plan the session put up. */
  MASTER_PLAN("master plan review"),
  /** The Master's answer to a question a session or the human put. */
  MASTER_ANSWER("master answer"),
  /** The Master's answer to a stopped task. */
  MASTER_STOP("master stop answer"),
  /** The triage role's reading of why a task stopped. */
  STOP_TRIAGE("stop triage"),
  /** One acceptance run checking a deployed change against its ticket. */
  ACCEPTANCE_CHECK("acceptance check"),
  /** Naming the branch of a task opened from a prompt — once per such task. */
  BRANCH_NAME("branch name"),
  /** Moving a work item or commenting on it: the one kind that writes to a tracker. */
  TRACKER_WRITE("tracker write"),
  /** One tick of a custom job: a read through the tools its owner listed, one fixed answer. */
  CUSTOM_JOB("custom job"),
  /** The refine role's one change for a recurring class, written as text from its prompt alone. */
  REFINE_CHANGE("refine change"),
  /** One delivery of a model channel: the tools its owner listed may act, never a read only. */
  CHANNEL_DELIVERY("channel delivery");

  private final String label;

  public String label() {
    return label;
  }

  /**
   * A mapping of text onto a command, a branch's name and a refine change read only their prompt.
   */
  public boolean readsTools() {
    return this != COMMAND_MAP && this != BRANCH_NAME && this != REFINE_CHANGE;
  }

  /** A call that writes is never asked again on an unreadable answer: the write may have landed. */
  public boolean repeatsUnreadAnswer() {
    return this != TRACKER_WRITE && this != CHANNEL_DELIVERY;
  }

  /** The tool calls after which a read is told once to answer from what it has read. */
  public OptionalInt answerNowAfterCalls() {
    return this == MASTER_REVIEW ? OptionalInt.of(12) : OptionalInt.empty();
  }

  /** A round, plan and answer are held to the reply rules; a stop answer has its own form. */
  public boolean heldToReplyRules() {
    return byMaster() && this != MASTER_STOP;
  }

  /** Whether the Master made the call. */
  public boolean byMaster() {
    return this == MASTER_REVIEW
        || this == MASTER_PLAN
        || this == MASTER_ANSWER
        || this == MASTER_STOP;
  }

  public static TokenUsage masterSpend(Map<AssistantCallKind, TokenUsage> byKind) {
    return byKind.entrySet().stream()
        .filter(entry -> entry.getKey().byMaster())
        .map(Map.Entry::getValue)
        .reduce(TokenUsage.NONE, TokenUsage::plus);
  }
}
