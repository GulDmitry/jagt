package dev.jagt.orchestrator.flow;

import java.time.Duration;

/**
 * How long each step's beat may stay silent before it counts as missed; while {@code reachLost}
 * says jagt's own reach of a third party is lost, the clocks of the host read, the infra rerun and
 * the deploy are held.
 */
public record Budgets(
    Duration sessionTurn,
    Duration verification,
    Duration hostRead,
    Duration infraRerun,
    Duration judgeRound,
    Duration deploy,
    boolean reachLost) {

  public static Budgets uniform(Duration deadline) {
    return new Budgets(deadline, deadline, deadline, deadline, deadline, deadline, false);
  }

  public Budgets withVerification(Duration deadline) {
    return new Budgets(sessionTurn, deadline, hostRead, infraRerun, judgeRound, deploy, reachLost);
  }

  public Budgets withHostRead(Duration deadline) {
    return new Budgets(
        sessionTurn, verification, deadline, infraRerun, judgeRound, deploy, reachLost);
  }

  public Budgets withInfraRerun(Duration deadline) {
    return new Budgets(
        sessionTurn, verification, hostRead, deadline, judgeRound, deploy, reachLost);
  }

  public Budgets withDeploy(Duration deadline) {
    return new Budgets(
        sessionTurn, verification, hostRead, infraRerun, judgeRound, deadline, reachLost);
  }

  public Budgets withReachLost(boolean lost) {
    return new Budgets(sessionTurn, verification, hostRead, infraRerun, judgeRound, deploy, lost);
  }

  Duration deadline(ProgressStep step) {
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.SessionTurn turn -> sessionTurn;
      case ProgressStep.Verifying verifying -> verification;
      case ProgressStep.HostRead read -> hostRead;
      case ProgressStep.InfraRerun rerun -> infraRerun;
      case ProgressStep.JudgeRound round -> judgeRound;
      case ProgressStep.Deploy deploying -> deploy;
    };
  }
}
