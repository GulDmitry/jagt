package dev.jagt.orchestrator.surface.board;

import static dev.jagt.orchestrator.surface.board.BoardApiWorldModel.boardApi;
import static dev.jagt.orchestrator.surface.board.TestTaskViewsSnapshotBuilder.taskViewsSnapshot;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.role.HeaderChips.HeaderChip;
import dev.jagt.orchestrator.service.role.HeaderChips.Kind;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

class BoardApiControllerTasksTest {

  private final TaskViews taskViews = mock(TaskViews.class);

  @Test
  void reportsTheProjectsAlongsideTheTasks() {
    when(taskViews.snapshot())
        .thenReturn(taskViewsSnapshot().withProjects(List.of("demo")).build());

    var board = boardApi(taskViews).build().tasks();

    assertThat(board.projects()).containsExactly("demo");
  }

  @Test
  void servesTheBoardAsOneFlatObject() {
    when(taskViews.snapshot()).thenReturn(taskViewsSnapshot().build());

    var json =
        new JsonMapper()
            .readTree(new JsonMapper().writeValueAsString(boardApi(taskViews).build().tasks()));

    assertThat(json.propertyNames())
        .containsExactlyInAnyOrder(
            "tasks",
            "projects",
            "offers",
            "autoReview",
            "autoReviewEnabled",
            "jobs",
            "chips",
            "reach",
            "roleLogs",
            "branchStrategies",
            "phases");
  }

  @Test
  void servesTheMarksEverySourceAddsToTheHead() {
    when(taskViews.snapshot()).thenReturn(taskViewsSnapshot().build());
    var acting = new HeaderChip("header.acting", null, Kind.NOTE, null, null);
    var stopped = new HeaderChip("board-stopped", "unstop", Kind.PAUSED, 7L, null);
    BoardApiController board =
        boardApi(taskViews)
            .withChips(List.of(() -> List.of(acting), () -> List.of(stopped)))
            .build();

    assertThat(board.tasks().header().chips()).containsExactly(acting, stopped);
  }

  @Test
  void tellsTheBoardWhereJagtLostItsReach() {
    var reach = new ReachLedger();
    var lost =
        new ReachLost(
            "glab",
            "git.example.invalid",
            List.of("glab", "auth", "login"),
            "glab not logged in to git.example.invalid");
    reach.lost(lost);
    when(taskViews.snapshot()).thenReturn(taskViewsSnapshot().build());
    BoardApiController board = boardApi(taskViews).withReach(reach).build();

    assertThat(board.tasks().header().reach()).containsExactly(lost);
  }

  @Test
  void servesTheStatusOfEveryJobTheBackendRuns() {
    BackgroundJob poll = mock(BackgroundJob.class);
    when(poll.id()).thenReturn("poll-reviews");
    BoardApiController board = boardApi(taskViews).withJobs(List.of(poll)).build();

    assertThat(board.jobs()).extracting(JobScheduler.Status::id).containsExactly("poll-reviews");
  }

  @Test
  void tellsTheBoardHowManyJobsTheBackendRuns() {
    BackgroundJob poll = mock(BackgroundJob.class);
    when(poll.id()).thenReturn("poll-reviews");
    when(taskViews.snapshot()).thenReturn(taskViewsSnapshot().build());
    BoardApiController board = boardApi(taskViews).withJobs(List.of(poll)).build();

    assertThat(board.tasks().header().jobs().count()).isEqualTo(1);
  }

  @Test
  void handsTheBrowserTheStreamTheEventSourceOpened() {
    TaskEventStream stream = mock(TaskEventStream.class);
    SseEmitter browser = new SseEmitter(0L);
    when(stream.open()).thenReturn(browser);
    BoardApiController board = boardApi(taskViews).withStream(stream).build();

    assertThat(board.events()).isSameAs(browser);
  }

  @Test
  void saysWhetherTheUnattendedPollRunsAtAllEvenWithNoTasks() {
    when(taskViews.snapshot()).thenReturn(taskViewsSnapshot().withAutoReview(true).build());

    var board = boardApi(taskViews).build().tasks();

    assertThat(board.cadence().autoReviewEnabled()).isTrue();
    assertThat(board.cadence().autoReview()).isEqualTo("auto-review on");
  }

  @Test
  void offersOnCardTheReportThatDeclaresItselfForThatTask() {
    BoardApiController board =
        boardApi(taskViews).withCommands(List.of(new FakeRepliesCommand())).build();
    TaskView drafted =
        TaskView.of(
            new FlowRules(new TaskChart(Composition.builtIn())),
            "ABC-1",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build(),
            RoundState.of(AgentReport.PLAIN, true),
            AutoReviewWatch.none(),
            Map.of());
    TaskView quiet =
        TaskView.of(
            new FlowRules(new TaskChart(Composition.builtIn())),
            "ABC-2",
            TaskStateBuilder.of("demo", "/wt2", TaskStatus.REVIEW_PENDING).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of());
    when(taskViews.snapshot())
        .thenReturn(
            taskViewsSnapshot()
                .withTasks(List.of(drafted, quiet))
                .withProjects(List.of("demo"))
                .build());

    var offers = board.tasks().offers();

    assertThat(offers).containsExactly(Map.entry("ABC-1", List.of("replies")));
  }
}
