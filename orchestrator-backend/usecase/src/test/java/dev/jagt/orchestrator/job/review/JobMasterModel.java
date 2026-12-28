package dev.jagt.orchestrator.job.review;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.job.verdict.MasterReviewJob;
import dev.jagt.orchestrator.job.verdict.MasterRuling;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterBriefs;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.NamedTickets;
import dev.jagt.orchestrator.service.master.PanelPlan;
import dev.jagt.orchestrator.service.master.PanelReview;
import dev.jagt.orchestrator.service.master.PlanScope;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.service.master.ReviewedRounds;
import dev.jagt.orchestrator.service.master.RoleYields;
import dev.jagt.orchestrator.service.master.RoundFingerprints;
import dev.jagt.orchestrator.service.master.RoundQuotes;
import dev.jagt.orchestrator.service.master.RoundSources;
import dev.jagt.orchestrator.service.master.TicketReaches;
import dev.jagt.orchestrator.service.round.UnansweredFindings;
import dev.jagt.orchestrator.service.turn.TurnMarks;

final class JobMasterModel {

  private JobMasterModel() {}

  static MasterReviewJob of(
      StateService state,
      JobConfigModel base,
      JobGitModel git,
      JobChargesModel charges,
      MasterRuling ruling) {
    MasterReview stored = new MasterReview(new ReviewSeal(state));
    MasterBriefs briefs = new MasterBriefs(base.paths(), new SessionBrief(base.paths()));
    RoundSources sources =
        new RoundSources(
            new RoundQuotes(
                charges.facts(), new MasterDecisions(git.changes()), mock(NamedTickets.class)),
            new RoundFingerprints(charges.facts(), stored),
            new ReviewedRounds(),
            new TicketReaches(charges.charged(), base.config()),
            mock(PlanScope.class));
    MasterPanel panel =
        new MasterPanel(
            new PanelReview(
                charges.charged(), briefs, sources, stored, new RoleYields(base.config())),
            new PanelPlan(charges.charged(), briefs, sources, stored),
            sources,
            new TurnMarks(state),
            mock(UnansweredFindings.class));
    return new MasterReviewJob(state, base.config(), panel, stored, ruling);
  }
}
