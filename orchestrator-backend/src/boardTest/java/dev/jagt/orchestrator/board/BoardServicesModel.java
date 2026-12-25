package dev.jagt.orchestrator.board;

import dev.jagt.orchestrator.command.ReviewRepliesReport;
import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.terminal.CommandWindows;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.scenario.OpenedWindows;
import dev.jagt.orchestrator.service.session.SessionStreams;
import dev.jagt.orchestrator.surface.board.task.NaturalLanguageDispatch;
import lombok.AccessLevel;
import lombok.Getter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@MockitoBean(
    types = {
      AgentSessions.class,
      SessionNudges.class,
      McpHealth.class,
      TicketTexts.class,
      TaskWindows.class,
      WindowScreen.class,
      WindowInput.class
    })
class BoardServicesModel {

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private TerminalDriver terminal;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private EditorDriver editor;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private CommandService commands;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private TaskLauncher launcher;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private NaturalLanguageDispatch naturalLanguage;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private SessionTyping typing;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private SessionScreens screens;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private SessionRelay relay;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private OpenedWindows windows;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private SessionStreams streams;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private CommandWindows commandWindows;

  @Getter(AccessLevel.PROTECTED)
  @MockitoBean
  private ReviewSweepService reviewSweep;

  @Getter(AccessLevel.PROTECTED)
  @MockitoSpyBean
  private ReviewRepliesReport replies;

  protected BoardServicesModel() {}
}
