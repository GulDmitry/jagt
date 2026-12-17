package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAgentSessionsBuilder.agentSessions;
import static dev.jagt.orchestrator.service.TestAgentWindowsBuilder.agentWindows;
import static dev.jagt.orchestrator.service.TestCarriedBlockBuilder.carriedBlock;
import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static dev.jagt.orchestrator.service.TestDraftReadsBuilder.draftReads;
import static dev.jagt.orchestrator.service.TestFreshStartsBuilder.freshStarts;
import static dev.jagt.orchestrator.service.TestRelayDeliveryBuilder.relayDelivery;
import static dev.jagt.orchestrator.service.TestSessionActivityBuilder.sessionActivity;
import static dev.jagt.orchestrator.service.TestSessionKeyboardBuilder.sessionKeyboard;
import static dev.jagt.orchestrator.service.TestSessionLaunchBuilder.sessionLaunch;
import static dev.jagt.orchestrator.service.TestSessionNudgesBuilder.sessionNudges;
import static dev.jagt.orchestrator.service.TestSessionRelayBuilder.sessionRelay;
import static dev.jagt.orchestrator.service.TestSessionScreensBuilder.sessionScreens;
import static dev.jagt.orchestrator.service.TestSessionTypingBuilder.sessionTyping;

import java.io.IOException;
import java.nio.file.Path;
import lombok.With;

@With
public record TestSessionWorldBuilder(Path root) {

  public static TestSessionWorldBuilder sessionWorld() {
    return new TestSessionWorldBuilder(Path.of("/state"));
  }

  public Wired build(StateService state, SessionHostModel host) throws IOException {
    CarriedBlock carried = carriedBlock().build(host.changes(), host.roles().transcript());
    ConfigService config = configService().withRoot(root).build(host.roles().transcript());
    AgentWindows windows =
        agentWindows()
            .build(
                config,
                state,
                host.tasks(),
                host.screen(),
                sessionLaunch().build(config, state, host.runtime()));
    DraftReads drafts = draftReads().build(config, host.screen(), host.input(), host.roles());
    SessionActivity activity =
        sessionActivity().build(config, state, host.roles(), windows, drafts);
    FreshStarts starts = freshStarts().build(windows, drafts, state, host.roles(), carried);
    SessionNudges nudges = sessionNudges().build(state, windows, activity, drafts, starts);
    SessionRelay relay =
        sessionRelay()
            .build(
                state,
                windows,
                starts,
                relayDelivery().build(windows, activity, drafts, starts, nudges));
    SessionKeyboard keyboard =
        sessionKeyboard().build(host.input(), host.runtime(), host.roles(), windows, drafts);
    return new Wired(
        agentSessions().build(state, host.runtime(), host.roles(), windows),
        relay,
        sessionTyping().build(state, activity, keyboard, relay),
        nudges,
        sessionScreens().build(state, host.screen(), host.roles(), windows),
        starts,
        activity);
  }

  public record Wired(
      AgentSessions sessions,
      SessionRelay relay,
      SessionTyping typing,
      SessionNudges nudges,
      SessionScreens screens,
      FreshStarts freshStarts,
      SessionActivity activity) {}
}
