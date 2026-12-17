package dev.jagt.orchestrator.flow;

import java.util.List;

/** A piece of work in flight that jagt waits on; derived from the stored facts, never stored. */
public sealed interface ProgressStep {

  List<ProgressStep> ALL =
      List.of(
          new SessionTurn(),
          new Verifying(),
          new HostRead(),
          new InfraRerun(),
          new JudgeRound(),
          new Deploy());

  /** The key its beat is stored under. */
  String id();

  record SessionTurn() implements ProgressStep {
    @Override
    public String id() {
      return "SESSION_TURN";
    }
  }

  record Verifying() implements ProgressStep {
    @Override
    public String id() {
      return "VERIFICATION";
    }
  }

  record HostRead() implements ProgressStep {
    @Override
    public String id() {
      return "HOST_READ";
    }
  }

  record InfraRerun() implements ProgressStep {

    /** The reruns of one pipeline before the task stops. */
    public static final int RERUNS = 2;

    @Override
    public String id() {
      return "INFRA_RERUN";
    }
  }

  record JudgeRound() implements ProgressStep {
    @Override
    public String id() {
      return "JUDGE_ROUND";
    }
  }

  /** In flight until the post-merge pipeline reads green; the session may not leave. */
  record Deploy() implements ProgressStep {
    @Override
    public String id() {
      return "DEPLOY";
    }
  }
}
