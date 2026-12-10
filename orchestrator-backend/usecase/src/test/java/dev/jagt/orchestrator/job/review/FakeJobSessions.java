package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.CarriedBlock;
import dev.jagt.orchestrator.service.DraftReads;
import dev.jagt.orchestrator.service.FreshStarts;
import dev.jagt.orchestrator.service.RelayDelivery;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.session.SessionHosting;

record FakeJobSessions(
    SessionRelay relay, SessionTyping typing, AgentSessions sessions, SessionNudges nudges) {

  static FakeJobSessions of(
      StateService state, FakeJobFakes fakes, FakeJobConfig base, FakeJobGit git) {
    SessionHosting hosting =
        new SessionHosting(
            fakes.getHost(),
            base.runtime(),
            new AgentRoles(
                base.runtime(), base.runtime(), base.runtime(), base.runtime(), base.runtime()),
            new CarriedBlock(git.diffs(), base.runtime()));
    AgentWindows windows = new AgentWindows(base.config(), state, hosting, _ -> null);
    DraftReads drafts = new DraftReads(base.config(), hosting);
    FreshStarts starts = new FreshStarts(windows, drafts, state, hosting);
    SessionNudges nudges = new SessionNudges(state, hosting, windows, drafts, starts);
    SessionRelay sessionRelay =
        new SessionRelay(
            state, windows, starts, new RelayDelivery(hosting, windows, drafts, starts, nudges));
    SessionTyping typing = new SessionTyping(state, hosting, windows, drafts, sessionRelay);
    AgentSessions sessions = new AgentSessions(state, hosting, base.rules(), windows);
    return new FakeJobSessions(sessionRelay, typing, sessions, nudges);
  }
}
