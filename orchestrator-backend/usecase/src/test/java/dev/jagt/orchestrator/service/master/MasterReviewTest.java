package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterReviewTest {

  @TempDir private Path worktree;
  private final MasterReview stateless = new MasterReview(new ReviewSeal(mock(StateService.class)));
  private StateService state;
  private MasterReview reviews;
  private TaskState task;
  private TaskState taskInRound5;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(worktree).build();
    reviews = new MasterReview(new ReviewSeal(state));
    task = aliasedTask("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    taskInRound5 =
        task.withWork(
            w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())));
  }

  @Nested
  class VerdictReading {
    @Test
    void readsNothingFromTaskTheReviewerHasNotWrittenAbout() {

      assertThat(stateless.of(task)).isEmpty();
    }

    @Test
    void neverReadsVerdictBackOutOfTheFileWrittenForTheHuman() throws Exception {
      Files.writeString(worktree.resolve(MasterReview.FILE), "nothing wrong\n\nVERDICT: ready\n");

      assertThat(stateless.of(task)).isEmpty();
    }

    @Test
    void readsBackTheFindingsEveryRoleAnsweredWithTheRoleThatMadeThem() {
      Finding inverted =
          new Finding(
              "Foo.java",
              "the guard is inverted",
              "inverted guard",
              "blocking",
              "check()",
              "behaviour");
      state.putTask("a1", task);
      reviews.write(
          "a1",
          task,
          new StoredReview(
              1,
              "",
              "",
              "",
              List.of(
                  new RoleRead(
                      "acceptance",
                      new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE)),
                  new RoleRead(
                      "developer",
                      new Judgement(
                          "",
                          Verdict.NOT_READY,
                          List.of(inverted),
                          "",
                          List.of(),
                          "",
                          Press.NONE)))),
          "");

      var verdict = reviews.of(state.task("a1").orElseThrow()).orElseThrow();

      assertThat(verdict.kind()).isEqualTo(ReviewKind.NOT_READY);
      assertThat(verdict.findings()).containsExactly(new RoleFinding("developer", inverted));
    }

    @Test
    void theMasterHoldsReadTheRoundWhereTheVerdictFileStandsAsJagtWroteIt() {
      state.putTask("a1", taskInRound5);
      reviews.write("a1", taskInRound5, new StoredReview(5, "", "", "", List.of()), "");

      reviews.settle("a1", state.task("a1").orElseThrow());

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.READ);
    }

    @Test
    void isUnreadWhereNoRoleReadTheRound() {
      var verdict = MasterVerdict.of(new StoredReview(1, "", "", "", List.of()));

      assertThat(verdict.kind()).isEqualTo(ReviewKind.UNREAD);
    }

    @Test
    void takesOnlyReadyVerdictAsReady() {
      var ready = new MasterVerdict(ReviewKind.READY, List.of(), List.of(), List.of(), 1, "");
      var notReady =
          new MasterVerdict(ReviewKind.NOT_READY, List.of(), List.of(), List.of(), 1, "");

      assertThat(ready.kind()).isEqualTo(ReviewKind.READY);
      assertThat(notReady.kind()).isNotEqualTo(ReviewKind.READY);
    }
  }

  @Nested
  class VerdictFileWriting {
    @Test
    void writesTheFileForTheHumanBesideTheVerdict() {

      stateless.write("a1", task, new StoredReview(1, "", "", "", List.of()), "VERDICT: ready\n");

      assertThat(worktree.resolve(MasterReview.FILE)).content().isEqualTo("VERDICT: ready\n");
    }

    @Test
    void saysVerdictInWordsWithSpaceWhereTheKindHasAnUnderscore() {
      assertThat(
              new MasterVerdict(ReviewKind.NOT_READY, List.of(), List.of(), List.of(), 1, "")
                  .said())
          .isEqualTo("not ready");
    }

    @Test
    void saysNothingWasWrittenForTaskWithNoWorktree() {
      TaskState task = aliasedTask("proj", "  ", TaskStatus.REVIEW_PENDING).build();

      assertThat(
              stateless.write(
                  "a1", task, new StoredReview(1, "", "", "", List.of()), "VERDICT: ready\n"))
          .isInstanceOf(Writing.Unwritten.class);
    }

    @Test
    void saysTheVerdictWasNotWrittenWhereOnlyTheFileForTheHumanCould() throws Exception {
      Files.writeString(worktree.resolve(".jagt"), "in the way");

      Writing written =
          stateless.write(
              "a1", task, new StoredReview(1, "", "", "", List.of()), "VERDICT: ready\n");

      assertThat(written).isInstanceOf(Writing.Unwritten.class);
      assertThat(worktree.resolve(MasterReview.FILE)).content().isEqualTo("VERDICT: ready\n");
    }

    @Test
    void saysGoneAndLogsNothingWhereDoneRemovedTheWorktree() {
      Path removed = worktree.resolve("removed");
      TaskState gone = aliasedTask("proj", removed.toString(), TaskStatus.REVIEW_PENDING).build();
      state.putTask("a1", gone);
      try (FakeLogCapture log = new FakeLogCapture("dev.jagt.orchestrator.service.master")) {
        Writing written =
            reviews.write(
                "a1", gone, new StoredReview(1, "", "", "", List.of()), "VERDICT: ready\n");

        assertThat(written).isEqualTo(new Writing.Gone(removed.toString()));
        assertThat(removed).doesNotExist();
        assertThat(log.events()).isEmpty();
      }
    }

    @Test
    void logsErrorWhereTheFileInAnExistingWorktreeCannotBeWritten() throws Exception {
      Files.createDirectory(worktree.resolve(MasterReview.FILE));
      try (FakeLogCapture log = new FakeLogCapture("dev.jagt.orchestrator.service.master")) {
        stateless.write("a1", task, new StoredReview(1, "", "", "", List.of()), "VERDICT: ready\n");

        assertThat(log.events()).extracting(ILoggingEvent::getLevel).containsExactly(Level.ERROR);
      }
    }

    @Test
    void saysBothFilesWereWrittenWhereTheyWere() {

      assertThat(
              stateless.write(
                  "a1", task, new StoredReview(1, "", "", "", List.of()), "VERDICT: ready\n"))
          .isInstanceOf(Writing.Written.class);
    }
  }

  @Nested
  class HandBackStamping {
    @Test
    void doesNotTakeVerdictAskedAboutAnEarlierHandBackForTheOneInFrontHoweverLateItWasWritten() {
      TaskState handedBackAgain =
          aliasedTask("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(
                  w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())));
      state.putTask("a1", handedBackAgain);
      reviews.write("a1", handedBackAgain, new StoredReview(3, "", "", "", List.of()), "");

      reviews.settle("a1", state.task("a1").orElseThrow());

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.STANDS_IN);
    }

    @Test
    void doesNotTakeVerdictForHandBackTheSessionMadeAgainWithNoRelayBetween() {
      Turn handedBack = new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of());
      TaskState task =
          aliasedTask("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w -> w.withTurn(handedBack));
      state.putTask("a1", task);
      reviews.write("a1", task, new StoredReview(5, "", "", "", List.of()), "");

      TaskState handedBackAgain =
          state
              .task("a1")
              .orElseThrow()
              .withWork(w -> w.withTurn(handedBack.closed(6_000).closed(7_000)));
      state.putTask("a1", handedBackAgain);

      reviews.settle("a1", handedBackAgain);

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.STANDS_IN);
    }

    @Test
    void makesRestampedVerdictAnswerTheHandBackInFront() {
      state.putTask("a1", taskInRound5);
      reviews.write("a1", taskInRound5, new StoredReview(3, "abc123", "", "", List.of()), "");

      Optional<Writing> restamped = reviews.restamp("a1", state.task("a1").orElseThrow());

      assertThat(restamped).containsInstanceOf(Writing.Written.class);
      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.READ);
    }

    @Test
    void saysNothingWasRestampedWhereNoVerdictExists() {

      assertThat(stateless.restamp("a1", task)).isEmpty();
    }

    @Test
    void loadsVerdictStoredBeforeItKeptTheReportKindAsOneThatMatchesNoHandBack() throws Exception {
      Files.createDirectories(worktree.resolve(".jagt"));
      String stored = "{\"round\":3,\"ownDiff\":\"abc123\",\"reads\":[]}";
      Files.writeString(worktree.resolve(".jagt").resolve(MasterReview.STORED), stored);
      TaskState unsealed =
          aliasedTask("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
      TaskState task =
          unsealed.withWork(w ->
              w.withMaster(
                  Master.defaults()
                      .withSeal(
                          JagtJson.fingerprint(
                              stored.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                          0)));

      StoredReview review = stateless.stored(task).orElseThrow();

      assertThat(review.readsInputsOf(task, "abc123", "in1")).isFalse();
    }

    @Test
    void remembersTheKindOfTheHandBackItReadBesideTheOwnDiff() {
      TaskState task =
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .standing(sb -> sb.report(dev.jagt.orchestrator.task.turn.AgentReport.NO_CHANGES))
              .ticket(tb -> tb.alias("a1"))
              .build();
      state.putTask("a1", task);
      reviews.write("a1", task, StoredReview.of(task, "abc123", "in1", List.of()), "");

      StoredReview stored = reviews.stored(state.task("a1").orElseThrow()).orElseThrow();

      assertThat(stored.readsInputsOf(task, "abc123", "in1")).isTrue();
      assertThat(stored.readsInputsOf(task, "def456", "in1")).isFalse();
    }
  }

  @Nested
  class RoundRereads {
    @Test
    void theMasterReadsTheRoundAgainWhereTheVerdictFileWasDeleted() throws Exception {
      state.putTask("a1", taskInRound5);
      reviews.write("a1", taskInRound5, new StoredReview(5, "", "", "", List.of()), "");
      Files.delete(worktree.resolve(".jagt").resolve(MasterReview.STORED));

      reviews.settle("a1", state.task("a1").orElseThrow());

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.STANDS_IN);
    }

    @Test
    void settleAnswersGoneWhereTheTaskLeftTheStateBeforeItsSealWasCleared() throws Exception {
      state.putTask("a1", taskInRound5);
      reviews.write("a1", taskInRound5, new StoredReview(5, "", "", "", List.of()), "");
      TaskState sealed = state.task("a1").orElseThrow();
      Files.delete(worktree.resolve(".jagt").resolve(MasterReview.STORED));
      state.removeTask("a1");

      Writing settled = reviews.settle("a1", sealed);

      assertThat(settled).isEqualTo(new Writing.Gone("task a1"));
    }

    @Test
    void theMasterReadsTheRoundAgainWhereTheVerdictFileWasRewritten() throws Exception {
      state.putTask("a1", taskInRound5);
      reviews.write("a1", taskInRound5, new StoredReview(5, "", "", "", List.of()), "");
      Files.writeString(
          worktree.resolve(".jagt").resolve(MasterReview.STORED), "{\"round\":5,\"reads\":[]}");

      reviews.settle("a1", state.task("a1").orElseThrow());

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.STANDS_IN);
    }

    @Test
    void theMasterKeepsReadingTheRoundWhereTheVerdictFileCouldNotBeRead() throws Exception {
      state.putTask("a1", taskInRound5);
      reviews.write("a1", taskInRound5, new StoredReview(5, "", "", "", List.of()), "");
      Files.setPosixFilePermissions(
          worktree.resolve(".jagt").resolve(MasterReview.STORED), Set.of());

      reviews.settle("a1", state.task("a1").orElseThrow());

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.READ);
    }

    @Test
    void theMasterStandsInWhereTheVerdictFileItSealedDoesNotParse() throws Exception {
      Files.createDirectories(worktree.resolve(".jagt"));
      Files.writeString(worktree.resolve(".jagt").resolve(MasterReview.STORED), "not json");
      TaskState task =
          aliasedTask("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(
                  w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())))
              .withWork(w ->
                  w.withMaster(
                      Master.defaults()
                          .withSeal(
                              JagtJson.fingerprint(
                                  "not json".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                              5)));
      state.putTask("a1", task);

      reviews.settle("a1", state.task("a1").orElseThrow());

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.STANDS_IN);
    }

    @Test
    void theMasterReadsVerdictSealedWithoutItsRoundAsTheRoundItAnswers() throws Exception {
      Files.createDirectories(worktree.resolve(".jagt"));
      String stored = "{\"round\":3,\"reads\":[]}";
      Files.writeString(worktree.resolve(".jagt").resolve(MasterReview.STORED), stored);
      TaskState task =
          aliasedTask("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(
                  w -> w.withTurn(new Turn("round-not-ready", 3, "", 5_000, Map.of(), List.of())))
              .withWork(w ->
                  w.withMaster(
                      Master.defaults()
                          .withSeal(
                              JagtJson.fingerprint(
                                  stored.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                              0)));
      state.putTask("a1", task);

      reviews.settle("a1", state.task("a1").orElseThrow());

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.READ);
    }

    @Test
    void theMasterKeepsSealWrittenWhileTheCallerStillHeldTheOlderOne() {
      state.putTask("a1", taskInRound5);
      reviews.write("a1", taskInRound5, new StoredReview(5, "", "", "", List.of()), "");
      TaskState older =
          state
              .task("a1")
              .orElseThrow()
              .withWork(w -> w.withMaster(Master.defaults().withSeal("older", 5)));

      reviews.settle("a1", older);

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.READ);
    }

    @Test
    void theMasterKeepsSealWrittenWhileTheCallerSawTheVerdictFileGone() throws Exception {
      state.putTask("a1", taskInRound5);
      reviews.write("a1", taskInRound5, new StoredReview(5, "", "", "", List.of()), "");
      TaskState older =
          state
              .task("a1")
              .orElseThrow()
              .withWork(w -> w.withMaster(Master.defaults().withSeal("older", 5)));
      Files.delete(worktree.resolve(".jagt").resolve(MasterReview.STORED));

      reviews.settle("a1", older);

      assertThat(MasterPhase.of(state.task("a1").orElseThrow())).isEqualTo(MasterPhase.READ);
    }
  }

  @Nested
  class ForeignVerdictFiles {
    @Test
    void takesNoVerdictFromFileJagtDidNotWriteHoweverItNamesTheRoundInFront() throws Exception {
      state.putTask("a1", taskInRound5);
      reviews.write("a1", taskInRound5, new StoredReview(4, "", "", "", List.of()), "");
      Files.writeString(
          worktree.resolve(".jagt").resolve(MasterReview.STORED), "{\"round\":5,\"reads\":[]}");

      TaskState sealed = state.task("a1").orElseThrow();

      assertThat(reviews.of(sealed)).isEmpty();
    }

    @Test
    void takesNoVerdictFromFileWhenJagtStoredNoFingerprintForIt() throws Exception {
      Files.createDirectories(worktree.resolve(".jagt"));
      Files.writeString(
          worktree.resolve(".jagt").resolve(MasterReview.STORED), "{\"round\":0,\"reads\":[]}");

      assertThat(stateless.of(task)).isEmpty();
    }
  }
}
