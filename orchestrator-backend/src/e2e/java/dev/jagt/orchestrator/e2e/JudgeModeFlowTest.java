package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestJudgementBuilder.judgement;
import static dev.jagt.orchestrator.e2e.TestNewTaskBuilder.newTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.TaskProvisioning;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@MockitoSpyBean(types = Clock.class)
class JudgeModeFlowTest extends FlowHarness.World {

  private static final String TASK = "ABC-7";

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final TaskProvisioning provisioning;
  private final FlowHarness flow;

  @Autowired
  JudgeModeFlowTest(
      TaskProvisioning provisioning, ApplicationContext context, @LocalServerPort int port) {
    super();
    this.provisioning = provisioning;
    this.flow = new FlowHarness(context, workspace, TASK, port);
  }

  @BeforeEach
  void oneProjectAndTheMasterInJudge() throws Exception {
    E2eWorkspace.writeConfig(flow.configFile(), flow.repo(), "shared", false);
    Files.writeString(
        flow.configFile(), "  master: { mode: \"judge\" }\n", StandardOpenOption.APPEND);
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    flow.leaveNothingBehind();
  }

  @Test
  void leavesTheSessionsOwnQuestionForTheHuman() throws Exception {
    provisioning.initializeTask(newTask().build());

    flow.agentReports("IN_PROGRESS", "keep v2?", ", \"outcome\": \"question\"");
    flow.awaitRun("master-answer");
    flow.awaitRun("master-review");

    assertThat(flow.task().standing().message()).contains("keep v2?");
    verify(assistants.reviewer(), never()).review(any());
  }

  @Nested
  class WithTheWidgetFixed {

    @BeforeEach
    void theTaskHoldsItsFirstRound() throws Exception {
      provisioning.initializeTask(newTask().build());
      Files.writeString(flow.worktree().resolve("widget.txt"), "fixed\n");
      Files.writeString(flow.worktree().resolve("task_notes.md"), "widget fixed\n");
    }

    @Test
    void readsReadyRoundAndLeavesEveryPressToTheHuman() throws Exception {
      flow.judges(judgement().build());

      flow.agentReports("REVIEW_PENDING", "widget fixed", "");

      assertThat(flow.awaitReview()).contains("VERDICT: ready");
      flow.awaitRun("master-review");
      assertThat(flow.task().standing().status()).isEqualTo(TaskStatus.REVIEW_PENDING);
      assertThat(flow.task().standing().history())
          .extracting(StatusChange::status)
          .doesNotContain(TaskStatus.SHIPPING);
    }

    @Test
    void sendsNotReadyRoundBackToTheSessionThatWroteIt() throws Exception {
      flow.judges(
          judgement()
              .withVerdict(Verdict.NOT_READY)
              .withFindings(
                  List.of(
                      new Finding(
                          "widget.txt",
                          "the guard is inverted",
                          "inverted guard",
                          "blocking",
                          "",
                          "")))
              .build());

      flow.agentReports("REVIEW_PENDING", "widget fixed", "");

      flow.awaitTold("the guard is inverted");
      assertThat(
              flow.awaitTask(task -> task.standing().status() == TaskStatus.IN_PROGRESS)
                  .standing()
                  .status())
          .isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    void putsTheReviewersQuestionToTheHumanRatherThanAnsweringIt() throws Exception {
      flow.judges(
          judgement().withVerdict(Verdict.QUESTION).withQuestion("keep v2 beside v3?").build());

      flow.agentReports("REVIEW_PENDING", "widget fixed", "");

      assertThat(
              flow.awaitTask(task ->
                      task.standing().message() != null
                          && task.standing().message().contains("keep v2 beside v3?"))
                  .standing()
                  .report())
          .isEqualTo(AgentReport.QUESTION);
    }

    @Test
    void sweepAnswersNotReadableWhenTheHostHasNotYetAnsweredTheRequest() throws Exception {
      flow.judges(judgement().build());
      flow.agentReports("REVIEW_PENDING", "widget fixed", "");
      flow.awaitReview();
      flow.act("ship");
      flow.pushesTheRound();
      flow.agentReports(
          "CI_POLLING", "review request up", ", \"reviewRequestUrl\": \"" + flow.request() + "\"");

      assertThat(flow.act("sweep")).contains("read failed", flow.request());
    }

    @Test
    void shipsAndDeploysOnlyWhenTheHumanPresses() throws Exception {
      flow.judges(judgement().build());
      flow.agentReports("REVIEW_PENDING", "widget fixed", "");
      flow.awaitReview();

      assertThat(flow.act("ship")).contains("relayed to the agent");
      flow.pushesTheRoundAndReportsItsRequest();
      flow.act("sweep");
      flow.awaitRun("reconcile");
      assertThat(flow.task().standing().status()).isEqualTo(TaskStatus.REVIEWED);
      flow.awaitRun("master-deploy");
      assertThat(flow.task().standing().status()).isEqualTo(TaskStatus.REVIEWED);

      assertThat(flow.act("deploy")).contains("Merged " + TASK + " into dev", "DEPLOYED");
    }
  }
}
