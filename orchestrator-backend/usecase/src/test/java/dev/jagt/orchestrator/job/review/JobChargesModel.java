package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.KeptTicketTexts;
import dev.jagt.orchestrator.service.assistant.RoundReader;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.delivery.PushClearance;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.service.gate.GateRefusals;
import dev.jagt.orchestrator.service.gate.ToolGate;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TrustedGitState;
import dev.jagt.orchestrator.service.master.ChargedReviews;
import dev.jagt.orchestrator.service.master.ReviewedRounds;
import dev.jagt.orchestrator.service.master.RoundFacts;
import dev.jagt.orchestrator.service.usage.UsageLedger;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.service.worktree.change.ProtectedPaths;
import dev.jagt.orchestrator.testing.FakeHost;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

record JobChargesModel(RoundFacts facts, ChargedReviews charged) {

  static JobChargesModel of(
      StateService state, JobConfigModel base, JobGitModel git, JobFakesModel fakes) {
    UsageTracker usage =
        new UsageTracker(
            state, new UsageLedger(new JsonMapper(), base.paths().recordPaths(), fakes.getClock()));
    Assistants models = fakes.getAssistants().assistants();
    RoundFacts facts =
        new RoundFacts(
            new TicketTexts(models, usage, new KeptTicketTexts(base.paths())),
            git.diffs(),
            sessionRoles().withTranscript(base.runtime()).build(),
            new ReviewedRounds());
    ChargedReviews charged =
        new ChargedReviews(
            new RoundReader(models),
            usage,
            new TrustedGitState(
                state, new RepositoryReads(git.git(), FakeHost.machine(), git.removal())),
            List::of,
            new GateRefusals(
                state,
                new ToolGate(List.of()),
                new ProtectedPaths(base.config()),
                new PushClearance(
                    new ShipModes(base.config()),
                    base.config(),
                    new ReportRules(new TaskChart(Composition.builtIn())))));
    return new JobChargesModel(facts, charged);
  }
}
