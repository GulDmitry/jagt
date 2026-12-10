package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.CarriedBlock;
import dev.jagt.orchestrator.service.DraftReads;
import dev.jagt.orchestrator.service.FreshStarts;
import dev.jagt.orchestrator.service.RelayDelivery;
import dev.jagt.orchestrator.service.SessionLaunch;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.AgentRoles;

record FakeJobSessions(
    SessionRelay relay, SessionTyping typing, AgentSessions sessions, SessionNudges nudges) {

  static FakeJobSessions of(
      StateService state, FakeJobFakes fakes, FakeJobConfig base, FakeJobGit git) {
    AgentRoles roles =
        new AgentRoles(
            base.runtime(), base.runtime(), base.runtime(), base.runtime(), base.runtime());
    AgentWindows windows =
        new AgentWindows(
            base.config(),
            state,
            fakes.getHost(),
            fakes.getHost(),
            roles,
            new SessionLaunch(base.config(), state, base.runtime(), _ -> null));
    DraftReads drafts = new DraftReads(base.config(), fakes.getHost(), fakes.getHost(), roles);
    FreshStarts starts =
        new FreshStarts(
            windows, drafts, state, roles, new CarriedBlock(git.diffs(), base.runtime()));
    SessionNudges nudges =
        new SessionNudges(state, fakes.getHost(), fakes.getHost(), roles, windows, drafts, starts);
    SessionRelay sessionRelay =
        new SessionRelay(
            state,
            windows,
            starts,
            new RelayDelivery(
                fakes.getHost(), fakes.getHost(), roles, windows, drafts, starts, nudges));
    SessionTyping typing =
        new SessionTyping(
            state, fakes.getHost(), base.runtime(), roles, windows, drafts, sessionRelay);
    AgentSessions sessions =
        new AgentSessions(state, fakes.getHost(), base.runtime(), roles, base.rules(), windows);
    return new FakeJobSessions(sessionRelay, typing, sessions, nudges);
  }
}
