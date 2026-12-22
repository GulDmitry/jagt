package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestNewTaskBuilder.newTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.review.MergeRequestFacts;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = Clock.class)
final class ReviewAndDeployFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final ReviewWorldModel world;

  @Autowired
  ReviewAndDeployFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new ReviewWorldModel(context, workspace(), port);
  }

  @BeforeEach
  void oneProject() throws IOException {
    world.writesOneProject();
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @Test
  void opensNoRequestInTheRepositoryTheTaskNeverChanged() throws Exception {
    FlowHarness flow = world.getFlow();
    ConfigWorldModel.writeConfig(
        world.getPaths().configFile(),
        new LinkedHashMap<>(Map.of("proj", flow.paths().repo(), "web", flow.paths().webRepo())),
        "shared",
        false);

    world
        .getProvisioning()
        .initializeTask(
            NewTask.builder(ReviewWorldModel.TASK, "proj")
                .alsoIn(List.of("web"))
                .instructions("Move the api side")
                .title(ReviewWorldModel.TITLE)
                .ticketUrl("https://tracker.example/" + ReviewWorldModel.TASK)
                .build());
    Files.writeString(flow.paths().worktree().resolve("widget.txt"), "api side\n");
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "api side done\n");
    flow.agent().agentReports("REVIEW_PENDING", "api side done", "");

    String shipped = flow.agent().act("ship");

    assertThat(shipped).contains("nothing to ship in web");
    assertThat(Files.readString(flow.paths().worktree().resolve("task_context.md")))
        .contains("proj: " + flow.paths().worktree() + ", merges into main")
        .contains("reviewRequests={\"proj\": \"<its url>\"}")
        .doesNotContain("web: " + flow.paths().webWorktree());
  }

  @Test
  void closesTheTaskWhenSessionHandsBackWithNothingToShip() throws Exception {
    FlowHarness flow = world.getFlow();
    world
        .getProvisioning()
        .initializeTask(
            newTask()
                .withTask(ReviewWorldModel.TASK)
                .withProjects(List.of("proj"))
                .withInstructions("Check the plan")
                .build());

    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "nothing to change\n");
    flow.agent().agentReports("REVIEW_PENDING", "plan needed no change", "");

    TaskView card =
        world.getViews().all().stream()
            .filter(view -> ReviewWorldModel.TASK.equals(view.id()))
            .findFirst()
            .orElseThrow();
    assertThat(flow.awaits().task().standing().report()).isEqualTo(AgentReport.NO_CHANGES);
    assertThat(card.detail()).contains("done closes the task");
    assertThat(card.actions()).extracting(TaskView.ActionView::id).doesNotContain("ship");
  }

  @Test
  void keepsShipWhenSessionClaimsNoChangesOverCommitTheTargetLacks() throws Exception {
    FlowHarness flow = world.getFlow();
    world
        .getProvisioning()
        .initializeTask(
            newTask()
                .withTask(ReviewWorldModel.TASK)
                .withProjects(List.of("proj"))
                .withInstructions("Check the plan")
                .build());
    Files.writeString(flow.paths().worktree().resolve("widget.txt"), "api side\n");
    RepositoryWorldModel.git(flow.paths().worktree(), "add", "widget.txt");
    RepositoryWorldModel.git(flow.paths().worktree(), "commit", "-q", "-m", "api side");

    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "api side done\n");
    flow.agent().agentReports("REVIEW_PENDING", "nothing to do", ", \"outcome\": \"no_changes\"");

    TaskView card =
        world.getViews().all().stream()
            .filter(view -> ReviewWorldModel.TASK.equals(view.id()))
            .findFirst()
            .orElseThrow();
    assertThat(flow.awaits().task().standing().report()).isEqualTo(AgentReport.PLAIN);
    assertThat(card.actions()).extracting(TaskView.ActionView::id).contains("ship");
  }

  @Test
  void resumeAdoptsAnOpenRequestOnTheBranchThatIsAlreadyThere() throws Exception {
    FlowHarness flow = world.getFlow();
    RepositoryWorldModel.git(flow.paths().repo(), "branch", ReviewWorldModel.TASK, "main");
    when(assistants.codeHost().readMergeRequest(flow.paths().request()))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new MergeRequestFacts(
                        true,
                        ReviewWorldModel.TASK,
                        "main",
                        ReviewWorldModel.TASK + " " + ReviewWorldModel.TITLE)),
                TokenUsage.NONE));
    world.theTrackerKnowsTheTicket(assistants);

    String resumed =
        flow.agent()
            .post(
                "/api/commands/resume?about="
                    + java.net.URLEncoder.encode(
                        flow.paths().request(), java.nio.charset.StandardCharsets.UTF_8),
                "",
                Map.of());

    assertThat(resumed)
        .contains("Resumed " + ReviewWorldModel.TASK + " on its existing branch", "CI_POLLING");
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.CI_POLLING);
    assertThat(flow.awaits().task().placement().mrUrl()).isEqualTo(flow.paths().request());
    assertThat(flow.awaits().task().ticket().baseBranch()).isEqualTo("main");
    assertThat(flow.awaits().task().ticket().title()).isEqualTo(ReviewWorldModel.TITLE);
    assertThat(flow.paths().worktree().resolve("task_context.md")).exists();
  }
}
