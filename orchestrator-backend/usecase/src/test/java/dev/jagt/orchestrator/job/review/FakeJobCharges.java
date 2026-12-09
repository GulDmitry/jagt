package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.KeptTicketTexts;
import dev.jagt.orchestrator.service.assistant.RoundReader;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.git.TrustedGitState;
import dev.jagt.orchestrator.service.master.ChargedReviews;
import dev.jagt.orchestrator.service.master.RoundFacts;
import dev.jagt.orchestrator.service.usage.UsageLedger;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.testing.FakeHost;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

record FakeJobCharges(RoundFacts facts, ChargedReviews charged) {

  static FakeJobCharges of(
      StateService state, FakeJobConfig base, FakeJobGit git, FakeJobFakes fakes) {
    UsageTracker usage =
        new UsageTracker(
            state, new UsageLedger(new JsonMapper(), base.paths().recordPaths(), fakes.getClock()));
    Assistants models = fakes.getAssistants().assistants();
    RoundFacts facts =
        new RoundFacts(
            new TicketTexts(models, usage, new KeptTicketTexts(base.paths())),
            git.diffs(),
            base.runtime());
    ChargedReviews charged =
        new ChargedReviews(
            new RoundReader(models),
            usage,
            new TrustedGitState(
                state, new RepositoryReads(git.git(), FakeHost.machine(), git.removal())),
            List::of);
    return new FakeJobCharges(facts, charged);
  }
}
