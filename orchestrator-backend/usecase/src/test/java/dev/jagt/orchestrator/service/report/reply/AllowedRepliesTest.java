package dev.jagt.orchestrator.service.report.reply;

import static dev.jagt.orchestrator.service.TestAllowedRepliesBuilder.allowedReplies;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AllowedRepliesTest {

  private static final String CASES =
      """
      ## deploy

      step: deploy
      at: DEPLOYED
      by: jagt
      replies: IN_PROGRESS; plain, question
      The task is live.

      ## ship

      step: ship
      at: REVIEW_PENDING
      by: master
      replies: CI_POLLING; plain, no_changes
      The work is shipped.
      """;

  @TempDir private Path root;

  private StateService state;
  private AllowedReplies replies;

  @BeforeEach
  void wire() throws IOException {
    state = stateService().withRoot(root).build();
    replies = allowedReplies().withRoot(root).build(state);
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(root.resolve("roles/session/cases.md"), CASES);
  }

  @Test
  void holdsWhatTheCasesOfTheOpenStepTakesAndAProgressNote() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb ->
                wb.turn(
                    Turn.none()
                        .relayed("deploy", "a1b2", "", 100)
                        .withMark(Turn.sentKey("deploy"), "REVIEWED")))
            .build());

    Map<TaskStatus, Set<AgentReport>> allowed = replies.of("ABC-42");

    assertThat(allowed)
        .isEqualTo(
            Map.of(
                TaskStatus.IN_PROGRESS,
                Set.of(AgentReport.PLAIN, AgentReport.QUESTION),
                TaskStatus.DEPLOYED,
                Set.of(AgentReport.PLAIN)));
  }

  @Test
  void holdsWhatTheCaseOfTheOtherStepTakesWhenThatStepIsOpen() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .work(wb ->
                wb.turn(
                    Turn.none()
                        .relayed("ship", "d1", "", 100)
                        .withMark(Turn.sentKey("ship"), "REVIEW_PENDING")))
            .build());

    Map<TaskStatus, Set<AgentReport>> allowed = replies.of("ABC-42");

    assertThat(allowed)
        .isEqualTo(
            Map.of(TaskStatus.CI_POLLING, Set.of(AgentReport.PLAIN, AgentReport.NO_CHANGES)));
  }

  @Test
  void holdsNothingWhereNoTurnIsOpen() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());

    Map<TaskStatus, Set<AgentReport>> allowed = replies.of("ABC-42");

    assertThat(allowed).isEmpty();
  }

  @Test
  void holdsNothingWhereNoCaseNamesTheOpenStep() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb -> wb.turn(Turn.none().relayed("revert", "r1", "", 100)))
            .build());

    Map<TaskStatus, Set<AgentReport>> allowed = replies.of("ABC-42");

    assertThat(allowed).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "REVIEW_PENDING, SHIPPING, SHIPPING, PLAIN, true",
    "REVIEW_PENDING, SHIPPING, IN_PROGRESS, PLAIN, false",
    "REVIEW_PENDING, SHIPPING, SHIPPING, QUESTION, false",
    "SHIPPING, SHIPPING, SHIPPING, PLAIN, false",
    "REVIEW_PENDING, CI_POLLING, CI_POLLING, PLAIN, false"
  })
  void notesOnlyPlainReportRestatingTheStatusTheShipTurnMovedTheTaskTo(
      TaskStatus sentAt,
      TaskStatus current,
      TaskStatus reported,
      AgentReport kind,
      boolean expected) {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", current)
            .work(wb ->
                wb.turn(
                    Turn.none()
                        .relayed("ship", "d1", "", 100)
                        .withMark(Turn.sentKey("ship"), sentAt.name())))
            .build());

    boolean noted = replies.notes("ABC-42", reported, kind);

    assertThat(noted).isEqualTo(expected);
  }

  @Test
  void notesNothingWhenNoTurnIsOpen() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build());

    boolean noted = replies.notes("ABC-42", TaskStatus.SHIPPING, AgentReport.PLAIN);

    assertThat(noted).isFalse();
  }
}
