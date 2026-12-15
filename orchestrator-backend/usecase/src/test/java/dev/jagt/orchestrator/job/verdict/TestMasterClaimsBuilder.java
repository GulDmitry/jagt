package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import java.time.Clock;

public record TestMasterClaimsBuilder() {

  public static TestMasterClaimsBuilder masterClaims() {
    return new TestMasterClaimsBuilder();
  }

  public MasterClaims build(StateService state, Clock clock, AgentStatusReports statusReports) {
    return new MasterClaims(flowReports().claims(state, clock), statusReports);
  }
}
