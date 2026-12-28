package dev.jagt.orchestrator.surface.agent;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.ReportRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.port.agent.ToolGateEnvelope;
import dev.jagt.orchestrator.port.agent.ToolGateEnvelope.Kind;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.PushClearance;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.service.gate.GateRefusals;
import dev.jagt.orchestrator.service.gate.ToolGate;
import dev.jagt.orchestrator.service.worktree.change.ProtectedPaths;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

/** A tool gate over mocked state and config, the project sharing its branches through origin. */
record ToolGateWorldModel(
    TaskReducer reducer,
    StateService stateService,
    ConfigService configService,
    AgentToolGateController controller,
    TaskState inProgress) {

  static ToolGateWorldModel create() {
    ConfigService configService = mock(ConfigService.class);
    ToolGateEnvelope envelope = mock(ToolGateEnvelope.class);
    when(configService.project("proj"))
        .thenReturn(new ProjectConfig("/repo", "origin/main", "dev", List.of()));
    when(envelope.kindOf(any())).thenReturn(Kind.OTHER);
    when(envelope.kindOf("Bash")).thenReturn(Kind.SHELL);
    when(envelope.kindOf("Write")).thenReturn(Kind.FILE_WRITE);
    when(envelope.kindOf("Edit")).thenReturn(Kind.FILE_WRITE);
    when(envelope.kindOf("MultiEdit")).thenReturn(Kind.FILE_WRITE);
    when(envelope.kindOf("NotebookEdit")).thenReturn(Kind.FILE_WRITE);
    when(envelope.denial(any())).thenAnswer(call -> Map.of("denied", call.getArgument(0)));
    StateService stateService = mock(StateService.class);
    return new ToolGateWorldModel(
        new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {}),
        stateService,
        configService,
        new AgentToolGateController(
            stateService,
            Clock.fixed(Instant.ofEpochMilli(100_000), ZoneOffset.UTC),
            configService,
            envelope,
            new GateRefusals(
                stateService,
                new ToolGate(List.of()),
                new ProtectedPaths(configService),
                new PushClearance(
                    new ShipModes(configService),
                    configService,
                    new ReportRules(new TaskChart(Composition.builtIn()))))),
        TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS).build());
  }
}
