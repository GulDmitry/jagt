package dev.jagt.orchestrator.job;

import static dev.jagt.orchestrator.job.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.plan.TestStackOrderBuilder.stackOrder;
import static dev.jagt.orchestrator.service.report.TestMessageContextsBuilder.messageContexts;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.HandBack;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.review.ReachOffers;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.testing.FakeClock;

public record TestAgentStatusReportsBuilder() {

  public static TestAgentStatusReportsBuilder agentStatusReports() {
    return new TestAgentStatusReportsBuilder();
  }

  public AgentStatusReports build(
      StateService state, WorktreeChanges changes, ConfigService config) {
    return build(state, flowReports().build(state, new FakeClock()), changes, config);
  }

  public AgentStatusReports build(
      StateService state, FlowReports flow, WorktreeChanges changes, ConfigService config) {
    return new AgentStatusReports(
        state,
        new LinkRefusals(new ReachLedger(), (_, _) -> "", state),
        flow,
        new HandBack(
            changes,
            new Rounds(
                config,
                _ -> false,
                new ReachOffers(() -> false, () -> false, _ -> null, Facts.Host::defaults),
                _ -> null,
                new Checkers(new TaskChart(Composition.builtIn()))),
            config,
            stackOrder().build()),
        messageContexts().build(state, config));
  }
}
