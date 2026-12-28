package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestJudgementBuilder.judgement;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import java.io.IOException;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = {Clock.class, CodeHost.class})
final class MasterStalledFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final Clock clock;
  private final MasterWorldModel world;

  @Autowired
  MasterStalledFlowTest(Clock clock, ApplicationContext context, @LocalServerPort int port) {
    super();
    this.clock = clock;
    world = new MasterWorldModel(context, workspace(context), port);
  }

  @BeforeEach
  void theSessionWasHandedTheConflict() throws IOException, InterruptedException {
    world.theSessionWasHandedTheConflict();
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @Test
  void asksTheMasterFirstWhenConflictStallsAndRelaysItsAnswerToTheSession() throws Exception {
    FlowHarness flow = world.getFlow();
    ConfigWorldModel.stallConflictsAfterMinutes(flow.paths().configFile(), 1);
    flow.reviewer()
        .judges(
            judgement()
                .withFindings(
                    List.of(new Finding("", "keep both lines", "decided", "unguarded", "", "")))
                .build());

    world.advancesTheClock(clock);
    flow.awaits().awaitRun("deploy-conflict");
    flow.awaits().awaitRun("master-answer");

    flow.awaits().awaitTold("keep both lines");
    assertThat(
            flow.awaits()
                .task()
                .work()
                .currentConflict(flow.awaits().task().standing())
                .filter(Conflict::askedTheArbiter))
        .isPresent();
    assertThat(
            flow.awaits()
                .task()
                .work()
                .currentConflict(flow.awaits().task().standing())
                .map(Conflict::told)
                .isPresent())
        .isFalse();
    verify(world.getUserNotifier(), never())
        .notify(contains("deploy conflict stalled"), any(), any());
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
  }

  @Test
  void leavesStalledConflictToTheHumanWhenTheMastersAnswerIsUnusable() throws Exception {
    FlowHarness flow = world.getFlow();
    ConfigWorldModel.stallConflictsAfterMinutes(flow.paths().configFile(), 1);
    world.advancesTheClock(clock);
    flow.awaits().awaitRun("deploy-conflict");

    flow.awaits().awaitRun("master-answer");

    flow.awaits().awaitTask(task -> !task.work().arbiterOrNone().unanswered().isEmpty());
    assertThat(flow.awaits().task().work().arbiterOrNone().unanswered())
        .isEqualTo(flow.awaits().task().standing().askedDigest());
    assertThat(flow.awaits().task().standing().message()).startsWith("The deploy conflict stalled");
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
  }

  @Test
  void tellsTheHumanOnceConflictStallsAgainAfterTheMasterWasAskedAndPressesNothing()
      throws Exception {
    FlowHarness flow = world.getFlow();
    ConfigWorldModel.stallConflictsAfterMinutes(flow.paths().configFile(), 1);
    world.advancesTheClock(clock);
    flow.awaits().awaitRun("deploy-conflict");
    flow.awaits()
        .awaitTask(task ->
            task.work()
                .currentConflict(task.standing())
                .filter(Conflict::askedTheArbiter)
                .isPresent());

    world.advancesTheClock(clock);
    flow.awaits().awaitRun("deploy-conflict");

    assertThat(
            flow.awaits()
                .task()
                .work()
                .currentConflict(flow.awaits().task().standing())
                .filter(conflict -> conflict.told() != null))
        .isPresent();

    verify(world.getUserNotifier(), timeout(10_000).times(1))
        .notify(contains("deploy conflict stalled"), any(), any());
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
    assertThat(RepositoryWorldModel.git(flow.paths().origin(), "log", "-1", "--format=%s", "dev"))
        .contains("Someone else changed widget.txt");
  }
}
