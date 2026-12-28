package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestJudgementBuilder.judgement;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Files;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = Clock.class)
final class MasterModeFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final MasterWorldModel world;

  @Autowired
  MasterModeFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new MasterWorldModel(context, workspace(context), port);
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.MasterModeCase#plans")
  void readsAndStartsPlanAsTheModeAllows(MasterModeCase master) throws Exception {
    FlowHarness flow = world.getFlow();
    world.configuredFor(master);
    flow.reviewer().judges(judgement().withVerdict(master.verdict()).build());
    world.opensTheTask();
    Files.writeString(
        flow.paths().worktree().resolve("plan.md"),
        "## Acceptance criteria\n\n- [here] The widget sits left.\n\nMove the widget left.\n");

    flow.agent().agentReports("PLAN_PENDING", "plan written", "");

    assertThat(world.settledStatus(master)).isEqualTo(master.expected());
    assertThat(world.masterRead()).isEqualTo(master.read());
    assertThat(world.sessionBriefing()).contains(master.told());
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.MasterModeCase#questions")
  void answersSessionsQuestionAsTheModeAllows(MasterModeCase master) throws Exception {
    FlowHarness flow = world.getFlow();
    world.configuredFor(master);
    flow.reviewer()
        .judges(
            judgement()
                .withFindings(
                    List.of(new Finding("", "keep v2 beside v3", "decided", "unguarded", "", "")))
                .build());
    world.opensTheTask();

    flow.agent().agentReports("IN_PROGRESS", "keep v2?", ", \"outcome\": \"question\"");

    assertThat(world.settledStatus(master)).isEqualTo(master.expected());
    assertThat(world.masterRead()).isEqualTo(master.read());
    assertThat(world.sessionBriefing()).contains(master.told());
  }

  @Test
  void leavesPermissionTheSessionAsksForToTheHuman() throws Exception {
    FlowHarness flow = world.getFlow();
    ConfigWorldModel.writeConfig(
        flow.paths().configFile(),
        flow.paths().repo(),
        MasterModeCase.questions().findFirst().orElseThrow());
    flow.reviewer()
        .judges(
            judgement()
                .withFindings(List.of(new Finding("", "go ahead", "decided", "advice", "", "")))
                .build());
    world.opensTheTask();

    flow.agent()
        .agentReports(
            "IN_PROGRESS", "may I write outside the worktree?", ", \"outcome\": \"permission\"");

    flow.awaits().awaitRun("master-answer");
    assertThat(flow.reviewer().asked()).isFalse();
    assertThat(flow.awaits().task().standing().report()).isEqualTo(AgentReport.PERMISSION);
    assertThat(flow.awaits().taskContext()).isEqualTo("Fix the widget");
  }
}
