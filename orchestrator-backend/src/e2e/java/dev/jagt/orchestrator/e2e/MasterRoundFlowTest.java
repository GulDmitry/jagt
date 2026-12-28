package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestJudgementBuilder.judgement;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.io.IOException;
import java.time.Clock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
final class MasterRoundFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final MasterWorldModel world;

  @Autowired
  MasterRoundFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new MasterWorldModel(context, workspace(context), port);
  }

  @BeforeEach
  void theTaskHoldsItsFirstRound() throws IOException, InterruptedException {
    world.theTaskHoldsItsFirstRound();
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.MasterModeCase#rounds")
  void readsAndPressesRoundAsTheModeAllows(MasterModeCase master) throws Exception {
    FlowHarness flow = world.getFlow();
    world.configuredFor(master);
    flow.reviewer().judges(judgement().withVerdict(master.verdict()).build());

    flow.agent().agentReports("REVIEW_PENDING", "widget fixed", "");

    assertThat(world.settledStatus(master)).isEqualTo(master.expected());
    assertThat(world.masterRead()).isEqualTo(master.read());
    assertThat(world.sessionBriefing()).contains(master.told());
  }

  @Test
  void stampsTheShipItPressesAsTheMastersOwn() throws Exception {
    FlowHarness flow = world.getFlow();
    flow.reviewer().judges(judgement().build());

    flow.agent().agentReports("REVIEW_PENDING", "widget fixed", "");

    assertThat(
            flow.awaits()
                .awaitTask(task -> task.standing().status() == TaskStatus.SHIPPING)
                .standing()
                .history())
        .filteredOn(change -> change.status() == TaskStatus.SHIPPING)
        .extracting(StatusChange::origin)
        .containsExactly(ActionOrigin.MASTER);
  }
}
