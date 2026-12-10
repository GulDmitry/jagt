package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAgentSessionsBuilder.agentSessions;
import static dev.jagt.orchestrator.service.TestAgentWindowsBuilder.agentWindows;
import static dev.jagt.orchestrator.service.TestCarriedBlockBuilder.carriedBlock;
import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static dev.jagt.orchestrator.service.TestDraftReadsBuilder.draftReads;
import static dev.jagt.orchestrator.service.TestFreshStartsBuilder.freshStarts;
import static dev.jagt.orchestrator.service.TestRelayDeliveryBuilder.relayDelivery;
import static dev.jagt.orchestrator.service.TestSessionNudgesBuilder.sessionNudges;
import static dev.jagt.orchestrator.service.TestSessionRelayBuilder.sessionRelay;
import static dev.jagt.orchestrator.service.TestSessionScreensBuilder.sessionScreens;
import static dev.jagt.orchestrator.service.TestSessionTypingBuilder.sessionTyping;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import java.io.IOException;
import java.nio.file.Path;
import lombok.With;

@With
public record TestSessionWorldBuilder(Path root) {

  public static TestSessionWorldBuilder sessionWorld() {
    return new TestSessionWorldBuilder(Path.of("/state"));
  }

  public Wired build(
      StateService state,
      TaskWindows taskWindows,
      WindowScreen windowScreen,
      WindowInput windowInput,
      AgentRuntime runtime,
      AgentRoles roles,
      WorktreeDiffs changes)
      throws IOException {
    CarriedBlock carried = carriedBlock().build(changes, roles.transcript());
    ConfigService config = configService().withRoot(root).build(roles.transcript());
    AgentWindows windows =
        agentWindows().build(config, state, taskWindows, windowScreen, runtime, roles);
    DraftReads drafts = draftReads().build(config, windowScreen, windowInput, roles);
    FreshStarts starts = freshStarts().build(windows, drafts, state, roles, carried);
    SessionNudges nudges =
        sessionNudges().build(state, windowScreen, windowInput, roles, windows, drafts, starts);
    SessionRelay relay =
        sessionRelay()
            .build(
                state,
                windows,
                starts,
                relayDelivery()
                    .build(taskWindows, windowInput, roles, windows, drafts, starts, nudges));
    return new Wired(
        agentSessions().build(state, taskWindows, runtime, roles, windows),
        relay,
        sessionTyping().build(state, windowInput, runtime, roles, windows, drafts, relay),
        nudges,
        sessionScreens().build(state, windowScreen, roles, windows),
        starts);
  }

  public record Wired(
      AgentSessions sessions,
      SessionRelay relay,
      SessionTyping typing,
      SessionNudges nudges,
      SessionScreens screens,
      FreshStarts freshStarts) {}
}
