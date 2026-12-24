package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TaskViewRequestAndStopTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void asksBeforeEveryPressThatCannotBeTakenBackNamingTheBranchEachRepositoryWrites() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of(null, null, TaskStatus.APPROVED)
                .repos(List.of(TaskRepo.of("php", "/wt/php"), TaskRepo.of("java", "/wt/java")))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("php", "main"));

    assertThat(view.confirmations()).containsOnlyKeys("deploy", "revert", "done");
    assertThat(view.confirmations().get("deploy"))
        .contains("php → main")
        .contains("java → no deployBranch in jagt.yml");
  }

  @Test
  void carriesTheRequestAgeAndTheApprovalOnlyWhileRequestIsOpen() {
    TaskState open =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("api", "/wt").withMrUrl("http://host/mr/1")))
            .round(rb -> rb.requestOpenedAt(1_700_000_000_000L).approved(true))
            .build();
    TaskState none =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .round(rb -> rb.requestOpenedAt(1_700_000_000_000L).approved(true))
            .build();

    TaskView withRequest =
        TaskView.of(
            rules,
            "ABC-1",
            open,
            RoundState.of(open.standing().report(), false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));
    TaskView withoutRequest =
        TaskView.of(
            rules,
            "ABC-1",
            none,
            RoundState.of(none.standing().report(), false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(withRequest.requestOpenedAt()).isEqualTo(1_700_000_000_000L);
    assertThat(withRequest.approved()).isTrue();
    assertThat(withoutRequest.requestOpenedAt()).isZero();
    assertThat(withoutRequest.approved()).isNull();
  }

  @Test
  void readsTaskWithNoWatchAsOneNothingPolls() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
                .repos(List.of(TaskRepo.of("api", "/wt").withMrUrl("http://host/mr/1")))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            null,
            Map.of("api", "dev"));

    assertThat(view.owner()).isEqualTo(Owner.CI);
  }

  @Test
  @Tag("scenario:session-host/a-long-command")
  void namesTheCommandInFlightAsPartOfTheAgentWorking() {
    TaskState running =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults().withMovedAt(1).withCommand(new Session.Command("make", 5))))
            .build();

    TaskView view =
        TaskView.of(
            rules, "ABC-1", running, RoundState.NONE, AutoReviewWatch.none(), Map.of("api", "dev"));

    assertThat(view.statusLabel()).isEqualTo("agent working, running a command");
  }

  @Test
  void namesReviewedTaskAsAwaitingTheApprovalOfItsReviewers() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEWED).build(),
            RoundState.NONE,
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.statusLabel()).isEqualTo("awaiting approval");
  }

  @Test
  void namesTheMasterAsTheStatusLabelWhileItReadsTheRound() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING).build(),
            RoundState.NONE.withArbiterReading(true),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.statusLabel()).isEqualTo("master review");
  }

  @Test
  void abc42StoppedOnRoundsInActIsTheMastersToDecideBeforeItWasAsked() {
    TaskState stopped =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.ROUNDS, 5, "verify sent 3 rounds")))
            .build();
    Arbiter.Profile act = new Arbiter.Profile(MasterMode.ACT, java.util.Set.of());

    TaskView view =
        TaskView.of(
            rules,
            "ABC-42",
            stopped,
            RoundState.NONE.withArbiter(act),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.owner()).isEqualTo(Owner.AGENT);
    assertThat(view.attention()).isEqualTo(Attention.NONE);
    assertThat(view.statusLabel()).isEqualTo("master review");
    assertThat(view.actions()).extracting(TaskView.ActionView::id).contains("lift");
  }

  @Test
  void abc42StoppedOnRoundsInActIsTheHumansToLiftOnceTheMasterWasAsked() {
    TaskStop stop = new TaskStop(TaskStop.Trigger.ROUNDS, 5, "verify sent 3 rounds");
    TaskState asked =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.stop(stop).master(Master.defaults().withAskedStop(stop.key())))
            .build();
    Arbiter.Profile act = new Arbiter.Profile(MasterMode.ACT, java.util.Set.of());

    TaskView view =
        TaskView.of(
            rules,
            "ABC-42",
            asked,
            RoundState.NONE.withArbiter(act),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.owner()).isEqualTo(Owner.YOU);
    assertThat(view.ask()).isEqualTo("lift the stop — same round sent too often");
  }

  @Test
  void carriesTheStopsReasonEvidenceAdviceAndTimeWhereJagtStoppedTheTask() {
    TaskState stopped =
        TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
            .ticket(ticket -> ticket.title("Export the audit trail"))
            .work(wb ->
                wb.stop(
                    new TaskStop(
                        TaskStop.Trigger.SHIPS,
                        1_700_000_000_000L,
                        "a ship asked past 3 without a new note")))
            .build();

    TaskView view =
        TaskView.of(
            rules,
            "ABC-42",
            stopped,
            RoundState.of(stopped.standing().report(), false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.ask()).isEqualTo("lift the stop — ships with no new note");
    assertThat(view.title()).isEqualTo("Export the audit trail");
    assertThat(view.asking().hint()).doesNotContain("ships with no new note");
    assertThat(view.stop())
        .isEqualTo(
            new TaskView.Stop(
                TaskStop.Trigger.Kind.GUARD,
                "ships with no new note",
                "a ship asked past 3 without a new note",
                "Check a new note or commit waits to ship; if one does, report a jagt defect",
                1_700_000_000_000L,
                ""));
  }

  @Test
  void tellsYourPauseApartFromJagtStop() {
    TaskState paused =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.stop(new TaskStop(TaskStop.Trigger.PAUSE, 1_700_000_000_000L, "you paused it")))
            .build();

    TaskView view =
        TaskView.of(
            rules, "ABC-42", paused, RoundState.NONE, AutoReviewWatch.none(), Map.of("api", "dev"));

    assertThat(view.attention()).isEqualTo(Attention.OPTIONAL);
    assertThat(view.ask()).isEqualTo("you can lift the pause");
    assertThat(view.asking().hint()).contains("you paused this task", "lift your pause");
    assertThat(view.statusLabel()).isEqualTo("‖ paused");
    assertThat(view.stop()).extracting(TaskView.Stop::kind).isEqualTo(TaskStop.Trigger.Kind.PAUSE);
    assertThat(view.history().getLast().label()).isEqualTo("‖ paused");
  }
}
