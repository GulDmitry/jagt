package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.capability.ScenariosCapability;
import dev.jagt.orchestrator.capability.code.CodeLauncher;
import dev.jagt.orchestrator.capability.code.DiffCapability;
import dev.jagt.orchestrator.capability.session.FocusCapability;
import dev.jagt.orchestrator.capability.session.RunCapability;
import dev.jagt.orchestrator.capability.session.TaskViewer;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.scenario.ScenarioSessions;
import dev.jagt.orchestrator.testing.FakeEditorDriver;
import dev.jagt.orchestrator.testing.FakeScenarioReach;
import dev.jagt.orchestrator.testing.FakeShellEscapeReach;
import dev.jagt.orchestrator.testing.FakeTerminalDriver;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/**
 * The verbs a machine may lack the means for, over seams that answer: the editor, the terminal, the
 * acceptance session and the shell escape.
 */
final class FaultOpeningVerbsModel {

  private final SessionTyping sessionTyping =
      FaultUnscriptedModel.port(SessionTyping.class, "typing");
  private final ScenarioSessions scenarioSessions =
      FaultUnscriptedModel.port(ScenarioSessions.class, "scenario sessions");
  private final TicketTexts ticketTexts = FaultUnscriptedModel.port(TicketTexts.class, "tickets");

  private final TaskViewer taskViewer = FaultUnscriptedModel.port(TaskViewer.class, "viewer");

  List<TaskCapability> build(StateService state, CodeLauncher codeLauncher) {
    return List.of(
        new DiffCapability(codeLauncher, FakeEditorDriver.diffing()),
        new FocusCapability(taskViewer, new FakeTerminalDriver()),
        new RunCapability(sessionTyping, FakeShellEscapeReach.open()),
        new ScenariosCapability(scenarioSessions, ticketTexts, state, FakeScenarioReach.open()));
  }

  void close() {
    Stream.of(sessionTyping, scenarioSessions, ticketTexts, taskViewer)
        .forEach(Mockito.framework()::clearInlineMock);
  }
}
