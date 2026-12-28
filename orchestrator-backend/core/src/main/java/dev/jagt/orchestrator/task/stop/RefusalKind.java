package dev.jagt.orchestrator.task.stop;

import java.util.Locale;

/** What a refusal was of. */
public enum RefusalKind {

  /** A shell line the session was about to run. */
  SESSION_LINE,
  /** A status the task reported that its own status forbids. */
  STATUS_REPORT,
  /** Git config or a hook that changed since a human trusted them. */
  GIT_STATE,
  /** A write to a file the plan has not been approved for. */
  PLAN_FIRST,
  /** A write to a path its project keeps from sessions. */
  PROTECTED_PATH,
  /** A tool call of a model read that the read gate refused. */
  READ_GATE;

  public String label() {
    return name().toLowerCase(Locale.ROOT).replace('_', ' ');
  }
}
