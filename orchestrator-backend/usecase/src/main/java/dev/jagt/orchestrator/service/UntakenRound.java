package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.review.Untaken;

/** The untaken review round a session's instructions end with, so the first turn takes it. */
final class UntakenRound {

  static final String HEADING =
      "\n\n--- TAKE THIS REVIEW ROUND NOW: it is your instruction. Write review_replies.md,"
          + " or report outcome=question, and name the round in the report ---\n\n";

  private UntakenRound() {}

  static String in(TaskState task, String instructions) {
    Untaken untaken = task.round().untaken();
    return untaken == null || instructions.contains(untaken.brief())
        ? instructions
        : instructions + HEADING + untaken.brief();
  }
}
