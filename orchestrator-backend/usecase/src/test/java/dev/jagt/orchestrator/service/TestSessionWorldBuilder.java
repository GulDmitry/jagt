package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAgentSessionsBuilder.agentSessions;
import static dev.jagt.orchestrator.service.TestAgentWindowsBuilder.agentWindows;
import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static dev.jagt.orchestrator.service.TestDraftReadsBuilder.draftReads;
import static dev.jagt.orchestrator.service.TestFreshStartsBuilder.freshStarts;
import static dev.jagt.orchestrator.service.TestRelayDeliveryBuilder.relayDelivery;
import static dev.jagt.orchestrator.service.TestSessionActivityBuilder.sessionActivity;
import static dev.jagt.orchestrator.service.TestSessionKeyboardBuilder.sessionKeyboard;
import static dev.jagt.orchestrator.service.TestSessionLaunchBuilder.sessionLaunch;
import static dev.jagt.orchestrator.service.TestSessionNudgesBuilder.sessionNudges;
import static dev.jagt.orchestrator.service.TestSessionScreensBuilder.sessionScreens;
import static dev.jagt.orchestrator.service.TestSessionTypingBuilder.sessionTyping;
import static dev.jagt.orchestrator.service.relay.TestCarriedBlockBuilder.carriedBlock;
import static dev.jagt.orchestrator.service.relay.TestInstructionWriterBuilder.instructionWriter;
import static dev.jagt.orchestrator.service.relay.TestSessionRelayBuilder.sessionRelay;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.relay.CarriedBlock;
import dev.jagt.orchestrator.service.relay.InstructionWriter;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeRungProvisioning;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.UnaryOperator;
import lombok.With;

@With
public record TestSessionWorldBuilder(
    Path root, UnaryOperator<AgentWindows> windowsAs, HostMachine machine, String yaml) {

  public static TestSessionWorldBuilder sessionWorld() {
    return new TestSessionWorldBuilder(
        Path.of("/state"),
        UnaryOperator.identity(),
        FakeHost.machine(),
        "orchestrator:\n  projects: {}\n  agent:\n    submitWait: 0\n    draftPoll: 20ms\n");
  }

  public Wired build(StateService state, SessionHostModel host) throws IOException {
    SessionRoles roles = sessionRoles().withRunning(host.roles()).build();
    CarriedBlock carried = carriedBlock().build(host.changes(), host.roles().transcript());
    InstructionWriter writer = instructionWriter().build(state, carried, new FakeClock());
    ConfigService config =
        configService().withRoot(root).withYaml(yaml).build(host.roles().transcript());
    AgentWindows windows =
        windowsAs.apply(
            agentWindows()
                .build(
                    config,
                    state,
                    host.tasks(),
                    host.screen(),
                    sessionLaunch()
                        .build(
                            config,
                            state,
                            host.runtime(),
                            new FakeRungProvisioning(),
                            new FakeClock())));
    DraftReads drafts = draftReads().build(config, host.screen(), host.input(), state, roles);
    SessionActivity activity = sessionActivity().build(config, state, roles, windows, drafts);
    FreshStarts starts =
        freshStarts()
            .withHost(machine)
            .build(windows, drafts, state, roles, writer, config, new FakeClock());
    SessionNudges nudges = sessionNudges().build(state, windows, activity, drafts, starts);
    RelayDelivery delivery = relayDelivery().build(windows, activity, drafts, starts, nudges);
    SessionRelay relay = sessionRelay().build(state, starts, delivery, writer);
    SessionKeyboard keyboard =
        sessionKeyboard().build(host.input(), host.runtime(), roles, windows, drafts);
    return new Wired(
        agentSessions().build(state, host.runtime(), roles, windows),
        relay,
        sessionTyping().build(state, activity, keyboard, relay),
        nudges,
        sessionScreens().build(state, host.screen(), roles, windows),
        starts,
        activity,
        windows);
  }

  public record Wired(
      AgentSessions sessions,
      SessionRelay relay,
      SessionTyping typing,
      SessionNudges nudges,
      SessionScreens screens,
      FreshStarts freshStarts,
      SessionActivity activity,
      AgentWindows windows) {}
}
