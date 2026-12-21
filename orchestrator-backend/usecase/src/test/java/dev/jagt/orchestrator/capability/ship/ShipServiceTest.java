package dev.jagt.orchestrator.capability.ship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class ShipServiceTest {

  @TempDir private Path root;
  private ShipWorldModel world;

  @BeforeEach
  void oneProjectAndTasksAddressedByTheirId() {
    world = ShipWorldModel.of(root);
  }

  @Test
  void handsTheShipToTheAgentAndWaitsForTheRequestItOpens() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("Widget layout is off"))
                .build());

    Outcome outcome = world.ships().ship("ABC-42");

    verify(world.relay())
        .write(
            eq("ABC-42"),
            eq(Step.SHIP),
            contains("Push branch ABC-42."),
            any(SessionStanding.class));
    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
    assertThat(outcome.message()).contains("relayed to the agent", "SHIPPING");
    assertThat(outcome.stamp()).isEqualTo("shipping");
  }

  @Test
  void asksTheAgentForOneShortSentenceWhenNoTicketNamesTheTask() {
    world
        .state()
        .putTask(
            "worker-smoke-test",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb ->
                    tb.title(
                        "Worker smoke test, no ticket and no behaviour change: "
                            + "README.md lacks a new…"))
                .build());

    world.ships().ship("worker-smoke-test");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(world.relay())
        .write(
            eq("worker-smoke-test"),
            eq(Step.SHIP),
            instruction.capture(),
            any(SessionStanding.class));
    assertThat(instruction.getValue())
        .contains("ONE short imperative sentence you write")
        .doesNotContain("EXACTLY", "…", "STARTS with");
  }

  @Test
  void keepsTicketKeyAndSummaryAsTheTitleWhenTicketNamesTheTask() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb ->
                    tb.title("Widget layout is off").ticketUrl("https://tracker.example/ABC-42"))
                .build());

    world.ships().ship("ABC-42");

    assertThat(world.tasks().instructionShipped())
        .contains("EXACTLY \"ABC-42 Widget layout is off\"");
  }

  @Test
  void namesTheTasksOwnBaseBranchAsWhatTheRequestMergesIntoWhenItHasOne() {
    world
        .state()
        .putTask(
            "ABC-7",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t").baseBranch("feature/parent"))
                .build());

    world.ships().ship("ABC-7");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(world.relay())
        .write(eq("ABC-7"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    assertThat(instruction.getValue()).contains("merges into feature/parent");
  }

  @Test
  void refusesSecondShipWhileTheFirstIsStillRunning() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());
    AtomicReference<Outcome> reentrant = new AtomicReference<>();
    doAnswer(
            _ -> {
              reentrant.set(world.ships().ship("ABC-42"));
              return null;
            })
        .when(world.relay())
        .write(eq("ABC-42"), eq(Step.SHIP), anyString(), any(SessionStanding.class));

    world.ships().ship("ABC-42");

    assertThat(reentrant.get().message()).contains("already running");
    verify(world.relay())
        .write(eq("ABC-42"), eq(Step.SHIP), anyString(), any(SessionStanding.class));
  }

  @Test
  void tellsTheAgentToResolveOnlyTheThreadsItActuallyFixed() {
    var posting = ConfigFile.defaults();
    var notPosting =
        ConfigFile.defaults().withCodeReview(posting.codeReview().withPostReviewReplies(false));

    assertThat(ShipReplies.step(posting, true))
        .contains("Resolve threads exactly as your `<review_replies>` rules say");
    assertThat(ShipReplies.step(notPosting, true)).doesNotContain("Resolve threads");
  }

  @Test
  void refusesTaskThatIsNotThereNamingIt() {
    assertThatThrownBy(() -> world.ships().ship("ABC-9"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("No task ABC-9")
        .extracting("code")
        .isEqualTo(Refusal.Code.NO_SUCH_TASK);
  }

  @Test
  void saysItWaitsOnTheLostReachWhereTheRelayHoldsTheShip() {
    world
        .state()
        .putTask("ABC-42", TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build());
    when(world.relay().write(anyString(), eq(Step.SHIP), anyString(), any(SessionStanding.class)))
        .thenReturn(false);
    when(world.standing().waitingOn("ABC-42", Step.SHIP))
        .thenReturn(Optional.of("gh at git.example.test: token rejected"));

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.NOTHING);
    assertThat(outcome.message()).contains("waits on gh at git.example.test: token rejected");
  }
}
