package dev.jagt.orchestrator.surface.board;

import static dev.jagt.orchestrator.surface.board.TestTaskViewsSnapshotBuilder.taskViewsSnapshot;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.command.CommandReference;
import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.command.GlobalCommands;
import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobFaultBook;
import dev.jagt.orchestrator.job.JobScheduler;
import dev.jagt.orchestrator.job.JobSource;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.role.HeaderChips.HeaderChip;
import dev.jagt.orchestrator.service.role.HeaderChips.Kind;
import dev.jagt.orchestrator.service.role.model.ModelRoles;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

class BoardApiControllerTest {

  private final TaskViews taskViews = mock(TaskViews.class);
  private final TaskScheduler scheduler = mock(TaskScheduler.class);
  private final JobFaultBook faults = new JobFaultBook();
  private final BoardStop idleStop =
      new BoardStop(
          new OrchestratorPaths(
                  OrchestratorProperties.defaults()
                      .withRoot("/state")
                      .withStateFile("/state/state.json"),
                  FakeHost.machine())
              .markerPaths(),
          new FakeClock());
  private final BoardApiController api =
      new BoardApiController(
          taskViews,
          mock(TaskEventStream.class),
          new GlobalCommands(
              List.of(
                  new Declared("stats", "what the calls cost", true, 100),
                  new Declared("do", "start a task", false, 40))),
          new HeaderState(
              new JobScheduler(
                  new JobScheduler.Catalog(List.of(), List.of(), faults),
                  scheduler,
                  new FakeClock(),
                  mock(StateService.class),
                  idleStop),
              new ReachLedger(),
              new FakeClock(),
              List.of(),
              new ModelRoles(List.of())));

  @Test
  void servesEveryVerbThePaletteMustBeAbleToCompleteAndValidate() {
    var ids = api.commands().stream().map(CommandReference.Verb::id).toList();

    assertThat(ids)
        .contains(
            "ship", "sweep", "code", "diff", "deploy", "revert", "respawn", "done", "focus", "do",
            "stats");
  }

  @Test
  void saysWhichVerbsAreNothingWithoutTaskToApplyThemTo() {
    assertThat(
            api.commands().stream()
                .filter(CommandReference.Verb::takesTask)
                .map(CommandReference.Verb::id))
        .contains("ship")
        .doesNotContain("do", "stats");
  }

  @Test
  void offersTheEverydayVerbsBeforeTheRareOnes() {
    var ids = api.commands().stream().map(CommandReference.Verb::id).toList();

    assertThat(ids).startsWith("sweep", "ship", "do");
    assertThat(ids.indexOf("ship")).isLessThan(ids.indexOf("focus"));
    assertThat(ids.indexOf("deploy")).isLessThan(ids.indexOf("done"));
  }

  @Test
  void servesReportUnderTheIdOfTheCommandThatProducesIt() {
    assertThat(api.report("stats", null)).isEqualTo("stats report");
  }

  @Test
  void passesWhatTheBoardAsksAboutToTheCommandItself() {
    assertThat(api.report("stats", "a1")).isEqualTo("stats report about a1");
  }

  @Test
  void refusesToRunCommandThatIsNotReport() {
    assertThatThrownBy(() -> api.report("do", null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No report 'do'");
  }

  @Test
  void runsCommandThatIsNotReportWithWhatWasTypedAfterIt() {
    assertThat(api.execute("do", "a1").message()).isEqualTo("do report about a1");
  }

  @Test
  void refusesToRunReportAsCommand() {
    assertThatThrownBy(() -> api.execute("stats", null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No command 'stats' to run");
  }

  @Test
  void reportsTheProjectsAlongsideTheTasks() {
    when(taskViews.snapshot())
        .thenReturn(taskViewsSnapshot().withProjects(List.of("demo")).build());

    var board = api.tasks();

    assertThat(board.projects()).containsExactly("demo");
  }

  @Test
  void servesTheBoardAsOneFlatObject() {
    when(taskViews.snapshot()).thenReturn(taskViewsSnapshot().build());

    var json = new JsonMapper().readTree(new JsonMapper().writeValueAsString(api.tasks()));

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
        new BoardApiController(
            taskViews,
            mock(TaskEventStream.class),
            new GlobalCommands(List.of()),
            new HeaderState(
                new JobScheduler(
                    new JobScheduler.Catalog(List.of(), List.of(), faults),
                    scheduler,
                    new FakeClock(),
                    mock(StateService.class),
                    idleStop),
                new ReachLedger(),
                new FakeClock(),
                List.of(() -> List.of(acting), () -> List.of(stopped)),
                new ModelRoles(List.of())));

    assertThat(board.tasks().header().chips()).containsExactly(acting, stopped);
  }

  @Test
  void tellsTheBoardWhereJagtLostItsReach() {
    var reach = new ReachLedger();
    var lost =
        new dev.jagt.orchestrator.port.reach.ReachLost(
            "glab",
            "git.example.invalid",
            List.of("glab", "auth", "login"),
            "glab not logged in to git.example.invalid");
    reach.lost(lost);
    when(taskViews.snapshot()).thenReturn(taskViewsSnapshot().build());
    BoardApiController board =
        new BoardApiController(
            taskViews,
            mock(TaskEventStream.class),
            new GlobalCommands(List.of()),
            new HeaderState(
                new JobScheduler(
                    new JobScheduler.Catalog(List.of(), List.of(), faults),
                    scheduler,
                    new FakeClock(),
                    mock(StateService.class),
                    idleStop),
                reach,
                new FakeClock(),
                List.of(),
                new ModelRoles(List.of())));

    assertThat(board.tasks().header().reach()).containsExactly(lost);
  }

  @Test
  void servesTheStatusOfEveryJobTheBackendRuns() {
    BackgroundJob poll = mock(BackgroundJob.class);
    when(poll.id()).thenReturn("poll-reviews");
    BoardApiController board =
        new BoardApiController(
            taskViews,
            mock(TaskEventStream.class),
            new GlobalCommands(List.of()),
            new HeaderState(
                new JobScheduler(
                    new JobScheduler.Catalog(List.of(poll), List.of(), faults),
                    scheduler,
                    new FakeClock(),
                    mock(StateService.class),
                    idleStop),
                new ReachLedger(),
                new FakeClock(),
                List.of(),
                new ModelRoles(List.of())));

    assertThat(board.jobs()).extracting(JobScheduler.Status::id).containsExactly("poll-reviews");
  }

  @Test
  void tellsTheBoardHowManyJobsTheBackendRuns() {
    BackgroundJob poll = mock(BackgroundJob.class);
    when(poll.id()).thenReturn("poll-reviews");
    when(taskViews.snapshot()).thenReturn(taskViewsSnapshot().build());
    BoardApiController board =
        new BoardApiController(
            taskViews,
            mock(TaskEventStream.class),
            new GlobalCommands(List.of()),
            new HeaderState(
                new JobScheduler(
                    new JobScheduler.Catalog(List.of(poll), List.<JobSource>of(), faults),
                    scheduler,
                    new FakeClock(),
                    mock(StateService.class),
                    idleStop),
                new ReachLedger(),
                new FakeClock(),
                List.of(),
                new ModelRoles(List.of())));

    assertThat(board.tasks().header().jobs().count()).isEqualTo(1);
  }

  @Test
  void handsTheBrowserTheStreamTheEventSourceOpened() {
    TaskEventStream stream = mock(TaskEventStream.class);
    SseEmitter browser = new SseEmitter(0L);
    when(stream.open()).thenReturn(browser);
    BoardApiController board =
        new BoardApiController(
            taskViews,
            stream,
            new GlobalCommands(List.of()),
            new HeaderState(
                new JobScheduler(
                    new JobScheduler.Catalog(List.of(), List.of(), faults),
                    scheduler,
                    new FakeClock(),
                    mock(StateService.class),
                    idleStop),
                new ReachLedger(),
                new FakeClock(),
                List.of(),
                new ModelRoles(List.of())));

    assertThat(board.events()).isSameAs(browser);
  }

  @Test
  void saysWhetherTheUnattendedPollRunsAtAllEvenWithNoTasks() {
    when(taskViews.snapshot()).thenReturn(taskViewsSnapshot().withAutoReview(true).build());

    var board = api.tasks();

    assertThat(board.cadence().autoReviewEnabled()).isTrue();
    assertThat(board.cadence().autoReview()).isEqualTo("auto-review on");
  }

  @Test
  void offersOnCardTheReportThatDeclaresItselfForThatTask() {
    GlobalCommand drafts =
        new GlobalCommand() {
          @Override
          public String id() {
            return "replies";
          }

          @Override
          public String hint() {
            return "the drafted answers";
          }

          @Override
          public int rank() {
            return 20;
          }

          @Override
          public boolean report() {
            return true;
          }

          @Override
          public boolean offeredOn(TaskView task) {
            return task.draftedReplies();
          }

          @Override
          public String run(String tail) {
            return "";
          }
        };
    BoardApiController board =
        new BoardApiController(
            taskViews,
            mock(TaskEventStream.class),
            new GlobalCommands(List.of(drafts)),
            new HeaderState(
                new JobScheduler(
                    new JobScheduler.Catalog(List.of(), List.of(), faults),
                    scheduler,
                    new FakeClock(),
                    mock(StateService.class),
                    idleStop),
                new ReachLedger(),
                new FakeClock(),
                List.of(),
                new ModelRoles(List.of())));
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

  private record Declared(String id, String hint, boolean report, int rank)
      implements GlobalCommand {
    @Override
    public String run(String tail) {
      return tail.isBlank() ? id + " report" : id + " report about " + tail;
    }
  }
}
