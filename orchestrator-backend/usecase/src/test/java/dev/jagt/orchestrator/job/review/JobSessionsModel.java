package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.service.TestFreshStartsBuilder.freshStarts;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;

import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.AgentWindows;
import dev.jagt.orchestrator.service.DraftReads;
import dev.jagt.orchestrator.service.FreshStarts;
import dev.jagt.orchestrator.service.RelayDelivery;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.SessionKeyboard;
import dev.jagt.orchestrator.service.SessionLaunch;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.relay.CarriedBlock;
import dev.jagt.orchestrator.service.relay.ContextMigration;
import dev.jagt.orchestrator.service.relay.InstructionWriter;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeRungProvisioning;

record JobSessionsModel(
    SessionRelay relay,
    SessionTyping typing,
    AgentSessions sessions,
    SessionNudges nudges,
    SessionActivity activity) {

  static JobSessionsModel of(
      StateService state, JobFakesModel fakes, JobConfigModel base, JobGitModel git) {
    SessionRoles roles =
        sessionRoles()
            .withRunning(
                new AgentRoles(
                    base.runtime(), base.runtime(), base.runtime(), base.runtime(), base.runtime()))
            .build();
    AgentWindows windows =
        new AgentWindows(
            base.config(),
            state,
            fakes.getWindows(),
            fakes.getScreen(),
            new SessionLaunch(
                base.config(),
                state,
                base.runtime(),
                new StartGate(_ -> null, base.config(), FakeHost.machine(), new FakeClock()),
                new FakeRungProvisioning()));
    DraftReads drafts =
        new DraftReads(base.config(), fakes.getScreen(), fakes.getInput(), state, roles);
    SessionActivity activity = new SessionActivity(base.config(), state, roles, windows, drafts);
    InstructionWriter writer =
        new InstructionWriter(
            state, new CarriedBlock(git.diffs(), roles), new ContextMigration(), new FakeClock());
    FreshStarts starts =
        freshStarts().build(windows, drafts, state, roles, writer, base.config(), new FakeClock());
    SessionNudges nudges = new SessionNudges(state, windows, activity, drafts, starts);
    RelayDelivery delivery = new RelayDelivery(windows, activity, drafts, starts, nudges);
    SessionRelay sessionRelay = new SessionRelay(state, starts, delivery, writer);
    SessionKeyboard keyboard =
        new SessionKeyboard(fakes.getInput(), base.runtime(), roles, windows, drafts);
    SessionTyping typing = new SessionTyping(state, activity, keyboard, sessionRelay);
    AgentSessions sessions = new AgentSessions(state, base.runtime(), roles, base.rules(), windows);
    return new JobSessionsModel(sessionRelay, typing, sessions, nudges, activity);
  }
}
