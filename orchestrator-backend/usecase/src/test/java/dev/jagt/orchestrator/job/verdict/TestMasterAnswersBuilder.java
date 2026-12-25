package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.job.verdict.TestMasterClaimsBuilder.masterClaims;
import static dev.jagt.orchestrator.job.verdict.TestReviewPendingTaskBuilder.reviewPendingTask;

import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Path;
import lombok.With;

@With
public record TestMasterAnswersBuilder(Path root) {

  public static TestMasterAnswersBuilder masterAnswers() {
    return new TestMasterAnswersBuilder(Path.of("/state"));
  }

  public StepRelay relay(StateService state, SessionRelay sessions, SessionTyping typing)
      throws IOException {
    rolesRoot().withRoot(root).build();
    return stepRelay().withRoot(root).build(state, sessions, typing, new FakeClock());
  }

  public MasterAnswers answers(
      StepRelay relay,
      StateService state,
      MasterDecisions decisions,
      MasterAnswerPress press,
      AgentStatusReports statusReports) {
    return new MasterAnswers(
        relay, masterClaims().build(state, new FakeClock(), statusReports), decisions, press);
  }

  public TaskState reviewPending() {
    return reviewPendingTask().build(root);
  }
}
