package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class TaskViewTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  private final TaskReducer reducer =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  private static java.util.stream.Stream<org.junit.jupiter.params.provider.Arguments> watches() {
    return java.util.stream.Stream.of(
        org.junit.jupiter.params.provider.Arguments.of(AutoReviewWatch.watching(1L), Owner.CI),
        org.junit.jupiter.params.provider.Arguments.of(AutoReviewWatch.none(), Owner.CI),
        org.junit.jupiter.params.provider.Arguments.of(
            AutoReviewWatch.windowElapsed(24), Owner.YOU),
        org.junit.jupiter.params.provider.Arguments.of(AutoReviewWatch.offForTask(), Owner.YOU),
        org.junit.jupiter.params.provider.Arguments.of(AutoReviewWatch.noRound(), Owner.YOU));
  }

  @ParameterizedTest
  @org.junit.jupiter.params.provider.MethodSource("watches")
  void asksForHumanOnlyWhereAnExpectedPollHasStopped(AutoReviewWatch watch, Owner expected) {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://host/mr/1")))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            watch,
            Map.of("proj", "dev"));

    assertThat(view.owner()).isEqualTo(expected);
  }

  @Test
  void namesTheModelSessionRunsOnWhileItIsTierUp() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .build()
                .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 1))),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.identity().tier()).isEqualTo("opus");
  }

  @Test
  void namesNoModelForSessionOnItsOwn() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .build()
                .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 0))),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.identity().tier()).isNull();
  }

  @Test
  void servesTheTaskAsOneFlatObjectWithoutTheDraftedRepliesFlag() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
            RoundState.of(AgentReport.PLAIN, true),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    var json = new JsonMapper().readTree(new JsonMapper().writeValueAsString(view));

    assertThat(json.propertyNames())
        .containsExactlyInAnyOrder(
            "id",
            "alias",
            "project",
            "title",
            "tier",
            "masterRefusals",
            "status",
            "statusLabel",
            "phase",
            "owner",
            "attention",
            "ask",
            "hint",
            "actions",
            "confirmations",
            "detail",
            "detailKind",
            "ticketUrl",
            "reviewRequestUrl",
            "repos",
            "statusSince",
            "requestOpenedAt",
            "history",
            "deployed",
            "parts",
            "autoReview",
            "pipeline",
            "pipelineSaid",
            "pipelineUnread",
            "approved",
            "switches",
            "stop",
            "waiting",
            "unverified",
            "repliesWrittenAt",
            "handed",
            "kept",
            "coldAt");
  }

  @Test
  void servesEachActionAsOneFlatObject() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    var json = new JsonMapper().readTree(new JsonMapper().writeValueAsString(view));

    assertThat(json.get("actions").get(0).propertyNames())
        .containsExactlyInAnyOrder(
            "id",
            "label",
            "hint",
            "primary",
            "group",
            "readOnly",
            "again",
            "onRow",
            "apart",
            "rare",
            "key");
  }

  @Test
  void asksYouToAnswerTheSessionWhenItsHookReportedBlockingPromptWhileItsReportIsPlain() {
    TaskState working = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    TaskState asked =
        reducer
            .turns()
            .signed(
                working,
                new SessionSign.Asked("needs your permission", SessionSign.Asked.Channel.HOOK),
                1_000)
            .withWork(w ->
                w.withSession(
                    Session.defaults()
                        .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 500, null))
                        .withQuietSince(500)));

    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            asked,
            RoundState.of(asked.standing().report(), false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.owner()).isEqualTo(Owner.YOU);
    assertThat(view.ask()).isEqualTo("answer the session");
    assertThat(view.detail()).doesNotContain("agent stopped");
  }

  @Test
  void drawsNoButtonForRepositoryRemovalWhichIsOnlyTyped() {
    TaskState several =
        TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of("api", "/wt"), TaskRepo.of("web", "/wt2")))
            .build();

    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            several,
            RoundState.of(several.standing().report(), false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.actions()).extracting(TaskView.ActionView::id).doesNotContain("remove-repo");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "javascript:fetch('/api/tasks/a1/actions/deploy',{method:'POST'})",
        "JavaScript:alert(1)",
        "data:text/html,<script>alert(1)</script>",
        "file:///etc/passwd",
        "not a url at all"
      })
  void dropsLinkThatIsNotHttpRatherThanHandingItToAnAnchor(String hostile) {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl(hostile)))
                .ticket(tb -> tb.ticketUrl(hostile))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.ticketUrl()).isNull();
    assertThat(view.reviewRequestUrl()).isNull();
  }

  @Test
  @Tag("scenario:cold-prompts/a-question-waits-while-the-session-is-warm")
  void carriesWhenTheCacheGoesColdWhereTheMoveIsTheHumans() {
    TaskView view =
        TaskView.of(
                rules,
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build(),
                RoundState.of(AgentReport.PLAIN, false),
                AutoReviewWatch.none(),
                Map.of("proj", "dev"))
            .withCache(Session.defaults().withMovedAt(1_000), Duration.ofHours(1));

    assertThat(view.cache().coldAt()).isEqualTo(3_601_000);
  }

  @Test
  @Tag("scenario:cold-prompts/no-cache-line-without-a-human-move-or-a-lifetime")
  void carriesNoColdTimeWhereTheAgentHoldsTheMove() {
    TaskView view =
        TaskView.of(
                rules,
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
                RoundState.of(AgentReport.PLAIN, false),
                AutoReviewWatch.none(),
                Map.of("proj", "dev"))
            .withCache(Session.defaults().withMovedAt(1_000), Duration.ofHours(1));

    assertThat(view.cache().coldAt()).isZero();
  }
}
