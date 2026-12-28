package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.verdict.TestMasterClaimsBuilder.masterClaims;
import static dev.jagt.orchestrator.job.verdict.TestReviewPendingTaskBuilder.reviewPendingTask;
import static dev.jagt.orchestrator.service.TestOwedStopsBuilder.owedStops;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.service.master.RoleFinding;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import lombok.With;

@With
public record TestMasterVerdictsBuilder(Path root) {

  public static TestMasterVerdictsBuilder masterVerdicts() {
    return new TestMasterVerdictsBuilder(Path.of("/state"));
  }

  public StepRelay relay(StateService state, SessionRelay sessions, SessionTyping typing)
      throws IOException {
    rolesRoot().withRoot(root).build();
    return stepRelay().withRoot(root).build(state, sessions, typing, new FakeClock());
  }

  public MasterVerdicts verdicts(
      StepRelay relay,
      MasterShip ship,
      StateService state,
      MasterDecisions decisions,
      AgentStatusReports statusReports) {
    return new MasterVerdicts(
        relay,
        ship,
        masterClaims().build(state, new FakeClock(), statusReports),
        decisions,
        owedStops().build(state, new FakeClock()));
  }

  public MasterVerdicts verdicts(
      StateService state,
      SessionRelay sessions,
      SessionTyping typing,
      MasterShip ship,
      MasterDecisions decisions,
      AgentStatusReports statusReports)
      throws IOException {
    return verdicts(relay(state, sessions, typing), ship, state, decisions, statusReports);
  }

  public MasterVerdict guardInverted(long round) {
    return guardInverted(ReviewKind.NOT_READY, List.of(), round);
  }

  public MasterVerdict guardInverted(ReviewKind kind, List<String> questions, long round) {
    return new MasterVerdict(
        kind,
        List.of(
            new RoleFinding(
                "developer",
                new Finding("Foo.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
        List.of(),
        questions,
        round,
        "");
  }

  public MasterVerdict ready(long round) {
    return new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), round, "");
  }

  public MasterVerdict unprovenCallerBesideGuardInverted(long round) {
    return new MasterVerdict(
        ReviewKind.NOT_READY,
        List.of(
            new RoleFinding(
                "chaplain",
                new Finding(
                    "Api.java", "which caller still reads v2", "", "unproven", "", "behaviour")),
            new RoleFinding(
                "developer",
                new Finding("Foo.java", "the guard is inverted", "", "blocking", "", "behaviour"))),
        List.of(),
        List.of(),
        round,
        "");
  }

  public ConfigFile.ArbiterConfig acting() {
    return new ConfigFile.ArbiterConfig(
        "act", null, null, List.of("scope", "plan", "replan", "deploy", "revert"), null);
  }

  public ConfigFile.ArbiterConfig judging() {
    return new ConfigFile.ArbiterConfig("judge", null, null, List.of(), null);
  }

  public TaskState reviewPending() {
    return reviewPendingTask().build(root);
  }
}
