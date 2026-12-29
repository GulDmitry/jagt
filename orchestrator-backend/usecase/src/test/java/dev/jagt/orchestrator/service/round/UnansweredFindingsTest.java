package dev.jagt.orchestrator.service.round;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.ShipReadiness;
import dev.jagt.orchestrator.service.CodeReviewSettings;
import dev.jagt.orchestrator.service.HandBackDue;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class UnansweredFindingsTest {

  private final TaskRepo requested = TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/9");
  private final StateService state = mock(StateService.class);
  private final HandBackDue handBackDue = mock(HandBackDue.class);
  private final CodeReviewSettings settings = mock(CodeReviewSettings.class);
  private final WorktreeDiffs changes = mock(WorktreeDiffs.class);
  private final ShipReadiness readiness = mock(ShipReadiness.class);
  private final UnansweredFindings findings =
      new UnansweredFindings(state, handBackDue, settings, changes, readiness);
  private final RoundTrail.Round relayed =
      new RoundTrail.Round(1_000, 2, "a", RoundKey.stored("thread n1"));

  @Test
  void namesTheFindingsAwaitingTheSessionsBlockBeforeAnyRequestExists() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(handBackDue.unanswered(task)).thenReturn(Optional.of(relayed));

    assertThat(findings.awaiting("ABC-42"))
        .hasValueSatisfying(sentence ->
            assertThat(sentence).contains("2 finding(s)", "review_replies.md", "then ship"));
  }

  @Test
  void namesTheFindingsAwaitingTheSessionsBlockOnTaskThatHoldsRequest() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(List.of(requested))
            .build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(handBackDue.unanswered(task)).thenReturn(Optional.of(relayed));

    assertThat(findings.awaiting("ABC-42"))
        .hasValueSatisfying(sentence -> assertThat(sentence).contains("2 finding(s)"));
  }

  @Test
  void declinesTheShipOfTaskThatHoldsRequestUntilTheReviewReadItsTree() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(List.of(requested))
            .build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(handBackDue.unanswered(task)).thenReturn(Optional.empty());
    when(settings.holdsTheUnreadShip()).thenReturn(true);
    when(changes.reviewKey(task)).thenReturn("t1");

    assertThat(findings.awaiting("ABC-42"))
        .hasValueSatisfying(sentence -> assertThat(sentence).contains("has not read this change"));
  }

  @Test
  void namesTheReadTheShipWaitsFor() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(settings.holdsTheUnreadShip()).thenReturn(true);
    when(changes.reviewKey(task)).thenReturn("t1");

    assertThat(findings.awaiting("ABC-42"))
        .hasValueSatisfying(sentence -> assertThat(sentence).contains("has not read this change"));
  }

  @ParameterizedTest
  @CsvSource({
    "REVIEW_PENDING, false, true, true",
    "REVIEW_PENDING, true, true, false",
    "REVIEW_PENDING, false, false, false",
    "IN_PROGRESS, false, true, false"
  })
  void declinesTheShipUntilTheLedgerSaysTheCurrentTreeMayShip(
      TaskStatus status, boolean mayShip, boolean holds, boolean declined) {
    TaskState task = TaskStateBuilder.of("proj", "/wt", status).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(handBackDue.unanswered(task)).thenReturn(Optional.empty());
    when(settings.holdsTheUnreadShip()).thenReturn(holds);
    when(changes.reviewKey(task)).thenReturn("t1");
    when(readiness.mayShip("ABC-42", "t1")).thenReturn(mayShip);

    assertThat(findings.awaiting("ABC-42").isPresent()).isEqualTo(declined);
  }

  @Test
  void namesTheUntakenRoundTheSessionHasToTake() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .round(rb ->
                rb.untaken(
                    new dev.jagt.orchestrator.task.review.Untaken(
                        "a1b2c3d4e5f60718", java.util.List.of(), "ROUND")))
            .build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));
    when(handBackDue.unanswered(task)).thenReturn(Optional.of(relayed));

    assertThat(findings.awaiting("ABC-42"))
        .hasValueSatisfying(sentence ->
            assertThat(sentence)
                .contains("review_replies.md", "name round a1b2c3d4 in your report")
                .doesNotContain("review_replies.md, naming"));
  }
}
