package dev.jagt.orchestrator.service.turn.end;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.turn.end.TestReportedTurnTaskBuilder.reportedTurnTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NotesDue;
import dev.jagt.orchestrator.service.role.RoleTurnEndNote;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TurnEndVerdictsTest {

  private static final long NOW = 10_000_000_000L;

  private final ConfigService config = mock(ConfigService.class);
  private final TurnTree turnTree = mock(TurnTree.class);
  private final List<RoleTurnEndNote> noRoleNotes = List.of();
  private final NotesDue notes =
      new NotesDue(Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC));

  @Nested
  class TurnEndSendRules {
    @Test
    @Tag("scenario:runtime/a-turn-ends")
    void sendsOnTurnThatEndsWithOnlyReadCallSinceItBeganAskingToGoOnInTheSameTurn() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(3_000L))
              .ticket(tb -> tb.alias("a1"))
              .work(wb -> wb.session(Session.defaults().withWorkStartedAt(2_000L)))
              .build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(false, false, null));

      assertThat(answered)
          .isInstanceOfSatisfying(
              TurnEndVerdict.Refuse.class,
              refusal ->
                  assertThat(refusal.reason())
                      .contains("update_agent_status", "go on with the next step in this turn"));
    }

    @Test
    void sendsOnTurnThatEndsOnQuestionTheHumanAnsweredToStartIt() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.message("keep v2?").report(AgentReport.QUESTION))
              .ticket(tb -> tb.alias("a1"))
              .work(
                  wb -> wb.session(Session.defaults().withWorkStartedAt(2_000L).withReportedAt(0L)))
              .build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(false, false, null));

      assertThat(answered)
          .isInstanceOfSatisfying(
              TurnEndVerdict.Refuse.class,
              refusal -> assertThat(refusal.reason()).contains("update_agent_status"));
    }

    @Test
    void sendsOnTurnWhoseTextHoldsOpenQuestionsThatNoReportAsked() {
      TaskState task = reportedTurnTask("/wt", TaskStatus.IN_PROGRESS).build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of(
                  "ABC-1",
                  task,
                  new TurnEnding(false, false, "Done so far.\nOPEN QUESTIONS: keep v2?"));

      assertThat(answered)
          .isInstanceOfSatisfying(
              TurnEndVerdict.Refuse.class,
              refusal -> assertThat(refusal.reason()).contains("outcome=question"));
    }

    @Test
    void sendsOnTurnWithOpenQuestionsAtHumanOwnedStatusWhileRoundIsUntaken() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
              .ticket(tb -> tb.alias("a1"))
              .round(rb -> rb.untaken(new Untaken("abcdef0123", List.of(), "fix the note")))
              .work(wb ->
                  wb.session(Session.defaults().withWorkStartedAt(2_000L).withReportedAt(3_000L)))
              .build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(false, false, "OPEN QUESTIONS: keep v2?"));

      assertThat(answered)
          .isInstanceOfSatisfying(
              TurnEndVerdict.Refuse.class,
              refusal -> assertThat(refusal.reason()).contains("outcome=question"));
    }

    @Test
    void sendsOnTurnEndAtInProgressAfterProgressReportWithNothingRunning() {
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task = reportedTurnTask("/wt", TaskStatus.IN_PROGRESS).build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(false, false, null));

      assertThat(answered)
          .isInstanceOfSatisfying(
              TurnEndVerdict.Refuse.class,
              refusal -> assertThat(refusal.reason()).contains("after a progress report"));
    }

    @Test
    void sendsOnTurnEndOnceWhenTheNotesHaveFallenBehindTheWork(@TempDir Path worktree)
        throws Exception {
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("task_notes.md"), "old"),
          FileTime.fromMillis(NOW - 3_600_000L));
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task = reportedTurnTask(worktree.toString(), TaskStatus.IN_PROGRESS).build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(false, false, null));

      assertThat(answered)
          .isInstanceOfSatisfying(
              TurnEndVerdict.Refuse.class,
              refusal -> assertThat(refusal.reason()).contains("rewrite task_notes.md"));
    }
  }

  @Nested
  class TurnEndHoldRules {
    @Test
    void letsTurnEndWhoseStartIsUnknown() {
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task = aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(false, false, null));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
    }

    @Test
    void letsTurnWithOpenQuestionsEndAtHumanOwnedStatusWithoutAnUntakenRound() {
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task = reportedTurnTask("/wt", TaskStatus.REVIEW_PENDING).build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(false, false, "OPEN QUESTIONS: keep v2?"));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
          "OPEN QUESTIONS: none|false|WAIT",
          "open questions:   None.|false|WAIT",
          "no questions at all|false|WAIT",
          "OPEN QUESTIONS: keep v2?|true|PLAIN",
          "OPEN QUESTIONS: keep v2?|false|QUESTION"
        })
    void letsTurnEndWhoseTextAsksNothingWasSentBackOnceOrWasReportedAsked(
        String text, boolean sentOn, AgentReport report) {
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.message("keep v2?").report(report))
              .ticket(tb -> tb.alias("a1"))
              .work(wb ->
                  wb.session(Session.defaults().withWorkStartedAt(2_000L).withReportedAt(3_000L)))
              .build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(sentOn, false, text));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
    }

    @ParameterizedTest
    @ValueSource(longs = {2_000L, 3_000L})
    void letsTurnEndThatReportedSinceItBegan(long reportedAt) {
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
              .ticket(tb -> tb.alias("a1"))
              .work(wb ->
                  wb.session(
                      Session.defaults().withWorkStartedAt(2_000L).withReportedAt(reportedAt)))
              .build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(false, false, null));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
    }

    @ParameterizedTest
    @CsvSource({"QUESTION", "WAIT", "NO_CHANGES"})
    void letsTurnEndAtInProgressWhoseReportAsksWaitsOrChangedNothing(AgentReport report) {
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.report(report))
              .ticket(tb -> tb.alias("a1"))
              .work(wb ->
                  wb.session(Session.defaults().withWorkStartedAt(2_000L).withReportedAt(3_000L)))
              .build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(false, false, null));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
    }

    @Test
    void letsTurnEndAtInProgressAfterProgressReportWhenRefusalAlreadySentItOn() {
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task = reportedTurnTask("/wt", TaskStatus.IN_PROGRESS).build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(true, false, null));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
    }

    @ParameterizedTest
    @CsvSource({"true, false", "false, true"})
    void letsTurnEndThatWasAlreadySentOnOrWaitsOnBackgroundWork(boolean sentOn, boolean paused) {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .ticket(tb -> tb.alias("a1"))
              .work(
                  wb -> wb.session(Session.defaults().withWorkStartedAt(2_000L).withReportedAt(0L)))
              .build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(sentOn, paused, null));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
    }

    @Test
    void neverAsksForTheNotesAgainOnTurnEndTheFirstRefusalSentOn(@TempDir Path worktree)
        throws Exception {
      Files.setLastModifiedTime(
          Files.writeString(worktree.resolve("task_notes.md"), "old"),
          FileTime.fromMillis(NOW - 3_600_000L));
      TaskState task = reportedTurnTask(worktree.toString(), TaskStatus.IN_PROGRESS).build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, noRoleNotes)
              .of("ABC-1", task, new TurnEnding(true, false, null));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
    }
  }

  @Nested
  class NotesToHuman {
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void tellsTheHumanWhatTheRoleNotesWhetherOrNotTheTurnWasSentOn(boolean sentOn) {
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task = reportedTurnTask("/wt", TaskStatus.REVIEW_PENDING).build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, List.of(_ -> Optional.of("with the role")))
              .of("ABC-1", task, new TurnEnding(sentOn, false, null));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Tell("with the role"));
    }

    @Test
    void tellsTheHumanWhatTheRoleNotesWhileTheTurnWaitsOnBackgroundWork() {
      TaskState task = aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, List.of(_ -> Optional.of("with the role")))
              .of("ABC-1", task, new TurnEnding(false, true, null));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Tell("with the role"));
    }

    @Test
    void saysNothingAtHandedBackRoundNoRoleNotes() {
      when(config.load()).thenReturn(ConfigFile.defaults());
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
              .work(wb ->
                  wb.session(Session.defaults().withWorkStartedAt(2_000L).withReportedAt(3_000L)))
              .build();

      TurnEndVerdict answered =
          new TurnEndVerdicts(config, notes, turnTree, List.of(_ -> Optional.empty()))
              .of("ABC-1", task, new TurnEnding(false, false, null));

      assertThat(answered).isEqualTo(new TurnEndVerdict.Silent());
    }
  }
}
