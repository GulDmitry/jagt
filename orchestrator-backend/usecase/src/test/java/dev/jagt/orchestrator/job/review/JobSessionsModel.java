package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.CarriedBlock;
import dev.jagt.orchestrator.service.DraftReads;
import dev.jagt.orchestrator.service.FreshStarts;
import dev.jagt.orchestrator.service.RelayDelivery;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.SessionKeyboard;
import dev.jagt.orchestrator.service.SessionLaunch;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.AgentRoles;

record JobSessionsModel(
    SessionRelay relay,
    SessionTyping typing,
    AgentSessions sessions,
    SessionNudges nudges,
    SessionActivity activity) {

  static JobSessionsModel of(
      StateService state, JobFakesModel fakes, JobConfigModel base, JobGitModel git) {
    AgentRoles roles =
        new AgentRoles(
            base.runtime(), base.runtime(), base.runtime(), base.runtime(), base.runtime());
    AgentWindows windows =
        new AgentWindows(
            base.config(),
            state,
            fakes.getWindows(),
            fakes.getScreen(),
            new SessionLaunch(base.config(), state, base.runtime(), _ -> null));
    DraftReads drafts = new DraftReads(base.config(), fakes.getScreen(), fakes.getInput(), roles);
    SessionActivity activity = new SessionActivity(base.config(), state, roles, windows, drafts);
    FreshStarts starts =
        new FreshStarts(
            windows, drafts, state, roles, new CarriedBlock(git.diffs(), base.runtime()));
    SessionNudges nudges = new SessionNudges(state, windows, activity, drafts, starts);
    SessionRelay sessionRelay =
        new SessionRelay(
            state, windows, starts, new RelayDelivery(windows, activity, drafts, starts, nudges));
    SessionKeyboard keyboard =
        new SessionKeyboard(fakes.getInput(), base.runtime(), roles, windows, drafts);
    SessionTyping typing = new SessionTyping(state, activity, keyboard, sessionRelay);
    AgentSessions sessions = new AgentSessions(state, base.runtime(), roles, base.rules(), windows);
    return new JobSessionsModel(sessionRelay, typing, sessions, nudges, activity);
  }
}
