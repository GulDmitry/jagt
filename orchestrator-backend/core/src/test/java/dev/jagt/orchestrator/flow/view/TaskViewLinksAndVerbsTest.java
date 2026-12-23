package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TaskViewLinksAndVerbsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  private final TaskView workingTask =
      TaskView.of(
          rules,
          "ABC-1",
          TaskStateBuilder.of("api", "/api-wt", TaskStatus.IN_PROGRESS)
              .ticket(tb -> tb.alias("a1"))
              .build(),
          RoundState.of(AgentReport.PLAIN, false),
          AutoReviewWatch.none(),
          Map.of("api", "dev"));

  @Test
  void keepsRealLinksAndTrimsTheWhitespaceAroundThem() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                .repos(
                    List.of(
                        TaskRepo.of("proj", "/wt")
                            .withMrUrl("http://host.example.com/x/-/merge_requests/9")))
                .ticket(tb -> tb.ticketUrl("  https://tracker.example.com/browse/ABC-1  "))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.ticketUrl()).isEqualTo("https://tracker.example.com/browse/ABC-1");
    assertThat(view.reviewRequestUrl()).isEqualTo("http://host.example.com/x/-/merge_requests/9");
  }

  @Test
  void leavesBothLinksUnsetWhenTheTaskHasNone() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.ticketUrl()).isNull();
    assertThat(view.reviewRequestUrl()).isNull();
  }

  @Test
  void stillSaysSomethingWhenTheStoredRequestLinkWasUnusable() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("javascript:alert(1)")))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.detail())
        .isEqualTo("PROBLEM: review request link unusable: javascript:alert(1)");
  }

  @Test
  void carriesEveryRepositoryWithItsOwnRequestSoNoSurfaceHasToGuessWhichDiffIsWhich() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
                .repos(
                    List.of(
                        new TaskRepo(
                            "api",
                            "/api-wt",
                            "git@host:g/api.git",
                            "https://host/api/-/merge_requests/1"),
                        new TaskRepo(
                            "web",
                            "/web-wt",
                            "git@host:g/web.git",
                            "https://host/web/-/merge_requests/2")))
                .ticket(tb -> tb.alias("a1"))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev", "web", "dev"));

    assertThat(view.repos())
        .extracting(TaskView.RepoView::project, TaskView.RepoView::reviewRequestUrl)
        .containsExactly(
            tuple("api", "https://host/api/-/merge_requests/1"),
            tuple("web", "https://host/web/-/merge_requests/2"));
    assertThat(view.project()).isEqualTo("api");
  }

  @Test
  void doneStandsApartFromTheOtherVerbs() {
    assertThat(workingTask.actions())
        .filteredOn(TaskView.ActionView::apart)
        .extracting(TaskView.ActionView::id)
        .containsExactly("done");
  }

  @Test
  void doneCarriesNoKey() {
    assertThat(workingTask.actions())
        .filteredOn(action -> "done".equals(action.id()))
        .singleElement()
        .extracting(TaskView.ActionView::key)
        .isEqualTo("");
  }

  @Test
  void shipCarriesItsLetter() {
    assertThat(workingTask.actions())
        .filteredOn(action -> "ship".equals(action.id()))
        .singleElement()
        .extracting(TaskView.ActionView::key)
        .isEqualTo("s");
  }

  @Test
  void highlightsNoVerbWhileTheAgentHoldsTheMove() {
    assertThat(workingTask.actions()).noneMatch(TaskView.ActionView::primary);
  }

  @Test
  void highlightsTheMovesVerbWhereTheMoveIsTheHumans() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("api", "/api-wt", TaskStatus.CI_FAILED)
                .repos(List.of(TaskRepo.of("api", "/api-wt").withMrUrl("http://host/mr/1")))
                .ticket(tb -> tb.alias("a1"))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.actions())
        .filteredOn(TaskView.ActionView::primary)
        .extracting(TaskView.ActionView::id)
        .containsExactly("sweep");
  }

  @Test
  void onlyFocusRidesOnTheRowOfWorkingTask() {
    assertThat(workingTask.actions())
        .filteredOn(TaskView.ActionView::onRow)
        .extracting(TaskView.ActionView::id)
        .containsExactly("focus");
  }
}
