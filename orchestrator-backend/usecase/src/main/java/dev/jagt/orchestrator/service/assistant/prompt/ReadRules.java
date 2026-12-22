package dev.jagt.orchestrator.service.assistant.prompt;

/** Rules every read of an outside host carries, whichever driver asks. */
public final class ReadRules {

  /**
   * A model cannot otherwise tell "no such item" from "I never got to look"; the second must not
   * read as the first.
   */
  public static final String FAILURE =
      " Answer failure=\"\" ONLY when the host itself answered you: with an answer, or with a no"
          + " such item — that one is exists=false and empty fields. If ANYTHING stopped you from"
          + " reading it instead — no MCP tool for that host, a tool that errored, an"
          + " authentication or network failure, a denied permission — then failure=<one line"
          + " naming exactly what stopped you, and which tool or server it was>, and NEVER report"
          + " that as not existing. A tool asking for a site or cloud id gets one the host's own"
          + " listing of reachable sites answered, never one recalled or guessed.";

  private ReadRules() {}
}
