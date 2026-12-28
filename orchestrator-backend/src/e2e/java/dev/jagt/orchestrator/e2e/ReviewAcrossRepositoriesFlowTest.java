package dev.jagt.orchestrator.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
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
final class ReviewAcrossRepositoriesFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final ReviewWorldModel world;
  private final CodeHost codeHost;

  @Autowired
  ReviewAcrossRepositoriesFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new ReviewWorldModel(context, workspace(context), port);
    codeHost = context.getBean(CodeHost.class);
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @BeforeEach
  void theTaskSpansBothRepositories() throws IOException, InterruptedException {
    world.theTaskSpansBothRepositories(assistants, codeHost);
  }

  @Test
  void stopsAtTheRepositoryThatConflictsAndFinishesItOnTheNextDeploy() throws Exception {
    FlowHarness flow = world.getFlow();
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "both sides done\n");
    flow.agent().agentReports("REVIEW_PENDING", "both sides done", "");
    flow.agent().act("ship");
    world.bothSidesPushedAndRequestsReported();
    flow.agent().act("sweep");
    RepositoryWorldModel.commitOnDeployBranch(
        flow.paths().webRepo(), "widget.txt", "someone else's line\n");

    String conflicted = flow.agent().act("deploy");

    assertThat(conflicted)
        .contains(
            "CONFLICT merging web into dev",
            "Live on the deploy branch: proj",
            "NOT deployed: web");
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
    assertThat(RepositoryWorldModel.git(flow.paths().origin(), "log", "-1", "--format=%s", "dev"))
        .contains("Merge branch '" + ReviewWorldModel.TASK + "' into dev");
    assertThat(
            RepositoryWorldModel.git(flow.paths().webOrigin(), "log", "-1", "--format=%s", "dev"))
        .doesNotContain("Merge branch '" + ReviewWorldModel.TASK + "' into dev");

    Path resolveIn = flow.paths().webWorktree().resolveSibling("web-deploy");
    Files.writeString(resolveIn.resolve("widget.txt"), "both sides, resolved\n");
    RepositoryWorldModel.git(resolveIn, "add", "widget.txt");

    assertThat(flow.agent().act("deploy")).contains("DEPLOYED");
    assertThat(
            RepositoryWorldModel.git(flow.paths().webOrigin(), "log", "-1", "--format=%s", "dev"))
        .contains("Merge branch '" + ReviewWorldModel.TASK + "' into dev");
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.DEPLOYED);
  }

  @Test
  void oneSessionShipsAndDeploysEveryRepositoryTheTaskSpansAndTakesThemBackOutInReverse()
      throws Exception {
    FlowHarness flow = world.getFlow();
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "both sides done\n");
    flow.agent().agentReports("REVIEW_PENDING", "both sides done", "");

    String shipped = flow.agent().act("ship");

    assertThat(shipped).contains("relayed to the agent", "requests");
    assertThat(Files.readString(flow.paths().worktree().resolve("task_context.md")))
        .contains(
            "proj: " + flow.paths().worktree() + ", merges into main",
            "web: " + flow.paths().webWorktree() + ", merges into main",
            "reviewRequests={\"proj\": \"<its url>\", \"web\": \"<its url>\"}");
    world.bothSidesPushedAndRequestsReported();
    assertThat(
            RepositoryWorldModel.git(
                flow.paths().webOrigin(), "log", "-1", "--format=%s", ReviewWorldModel.TASK))
        .contains(ReviewWorldModel.TASK + " " + ReviewWorldModel.TITLE);
    assertThat(flow.awaits().task().repos())
        .extracting(dev.jagt.orchestrator.task.repo.TaskRepo::mrUrl)
        .containsExactly(flow.paths().request(), flow.paths().webRequest());
    assertThat(flow.awaits().task().standing().history())
        .extracting(StatusChange::status)
        .containsExactly(
            TaskStatus.NEW, TaskStatus.REVIEW_PENDING, TaskStatus.SHIPPING, TaskStatus.CI_POLLING);

    flow.agent().act("sweep");
    flow.awaits().awaitRun("reconcile");
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.APPROVED);

    assertThat(flow.agent().act("deploy")).contains("proj into dev", "web into dev", "DEPLOYED");
    assertThat(RepositoryWorldModel.git(flow.paths().origin(), "log", "-1", "--format=%s", "dev"))
        .contains("Merge branch '" + ReviewWorldModel.TASK + "' into dev");
    assertThat(
            RepositoryWorldModel.git(flow.paths().webOrigin(), "log", "-1", "--format=%s", "dev"))
        .contains("Merge branch '" + ReviewWorldModel.TASK + "' into dev");

    assertThat(flow.agent().act("revert"))
        .contains("reverted web on dev", "proj on dev", "REVERTED");
    assertThat(
            RepositoryWorldModel.git(flow.paths().webOrigin(), "log", "-1", "--format=%s", "dev"))
        .contains("Revert \"Merge branch '" + ReviewWorldModel.TASK + "' into dev\"");
  }
}
