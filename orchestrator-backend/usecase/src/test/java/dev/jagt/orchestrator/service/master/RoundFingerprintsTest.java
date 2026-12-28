package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.master.TestMasterReviewBuilder.masterReview;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RoundFingerprintsTest {

  private final RoundFacts facts = mock(RoundFacts.class);

  @TempDir private Path worktree;

  private StateService state;
  private MasterReview reviews;
  private RoundFingerprints fingerprints;
  private TaskState pending;

  @BeforeEach
  void setUp() {
    state = stateService().withRoot(worktree).build();
    reviews = new MasterReview(new ReviewSeal(state));
    fingerprints = new RoundFingerprints(facts, reviews);
    pending =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.lastActiveAt(5_000))
            .ticket(tb -> tb.alias("a1"))
            .build();
  }

  @Nested
  class PlanQuestion {
    @ParameterizedTest
    @CsvSource(
        delimiter = ';',
        value = {
          "QUESTION;git config changed;keep v2;true",
          "QUESTION;;keep v2;false",
          "QUESTION;git config changed;use v3;false",
          "READY;git config changed;keep v2;false"
        })
    void asksThePlanAgainOnlyWhereTheGitDistrustOrWhatTheHumanSaidMovedSinceTheQuestion(
        Verdict verdict, String parkedNow, String saidNow, boolean asked) {
      TaskState planned =
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING)
              .ticket(tb -> tb.alias("a1"))
              .gate(gb -> gb.gitTrust(new GitTrust(Map.of(), "git config changed")))
              .build();
      state.putTask("a1", planned);
      when(facts.plan(any())).thenReturn("1. add the v3 route");
      when(facts.humanSaid(any())).thenReturn(Optional.of(List.of("keep v2")));
      reviews.write(
          "a1",
          planned,
          new StoredReview(
              0,
              "",
              "PLAIN",
              fingerprints.planFingerprint(
                  planned, fingerprints.inputs("a1", planned).orElseThrow(), "git config changed"),
              List.of(
                  new RoleRead(
                      "planner",
                      new Judgement(
                          "", verdict, List.of(), "which route", List.of(), "", Press.NONE)))),
          "");
      TaskState now =
          state
              .task("a1")
              .orElseThrow()
              .withGate(g -> g.withGitTrust(new GitTrust(Map.of(), parkedNow)));
      when(facts.humanSaid(any())).thenReturn(Optional.of(List.of(saidNow)));

      boolean planAsked = fingerprints.planAsked("a1", now);

      assertThat(planAsked).isEqualTo(asked);
    }
  }

  @Nested
  class TriggersAndFingerprints {
    @Test
    void callsTheFirstReadOfRoundFirst() {
      TaskState task = aliasedTask("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
      when(facts.ownDiff(any())).thenReturn(Optional.of("abc123"));

      String trigger = fingerprints.trigger(task, "in1");

      assertThat(trigger).isEqualTo("first");
    }

    @Test
    void callsRereadOfTheSameInputsRetryAndChangedDiffChange() {
      state.putTask("a1", pending);
      reviews.write(
          "a1", pending, new StoredReview(1_000, "abc123", "PLAIN", "in1", List.of()), "");
      TaskState task = state.task("a1").orElseThrow();
      when(facts.ownDiff(any())).thenReturn(Optional.of("abc123"));
      String sameInputs = fingerprints.trigger(task, "in1");
      when(facts.ownDiff(any())).thenReturn(Optional.of("def456"));

      String changedDiff = fingerprints.trigger(task, "in1");

      assertThat(sameInputs).isEqualTo("retry");
      assertThat(changedDiff).isEqualTo("changed");
    }

    @Test
    void fingerprintsRoundByItsOwnDiffAndInputs() {
      TaskState task =
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
      when(facts.ownDiff(any())).thenReturn(Optional.of("abc123"));
      String first = fingerprints.fingerprint(task, "in1");
      String again = fingerprints.fingerprint(task, "in1");
      when(facts.ownDiff(any())).thenReturn(Optional.of("def456"));

      String other = fingerprints.fingerprint(task, "in1");

      assertThat(first).hasSize(32).isEqualTo(again).isNotEqualTo(other);
    }

    @Test
    void fingerprintsPlanByItsFileItsInputsAndWhyGitIsNotTrusted() {
      TaskState task =
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build();
      when(facts.plan(any())).thenReturn("step 1");
      String first = fingerprints.planFingerprint(task, "in1", "");
      String again = fingerprints.planFingerprint(task, "in1", "");
      String distrusted = fingerprints.planFingerprint(task, "in1", "git config changed");
      when(facts.plan(any())).thenReturn("step 1, step 2");

      String other = fingerprints.planFingerprint(task, "in1", "");

      assertThat(first).hasSize(32).isEqualTo(again).isNotEqualTo(other).isNotEqualTo(distrusted);
    }
  }

  @Nested
  class CarriedVerdict {
    @Test
    void keepsReadyVerdictWhenOnlyTheBaseMovedUnderTheTasksOwnDiff() {
      state.putTask("a1", pending);
      reviews.write("a1", pending, masterReview().build(), "");
      TaskState task = state.task("a1").orElseThrow();
      when(facts.ownDiff(any())).thenReturn(Optional.of("abc123"));

      var carried = fingerprints.carried("a1", task, "in1");

      assertThat(carried).isPresent();
      task = state.task("a1").orElseThrow();
      assertThat(MasterPhase.of(task)).isEqualTo(MasterPhase.READ);
    }

    @Test
    void readsTheRoundAnewWhenTheTasksOwnDiffChanged() {
      state.putTask("a1", pending);
      reviews.write("a1", pending, masterReview().build(), "");
      TaskState task = state.task("a1").orElseThrow();
      when(facts.ownDiff(any())).thenReturn(Optional.of("def456"));

      var carried = fingerprints.carried("a1", task, "in1");

      assertThat(carried).isEmpty();
      assertThat(MasterPhase.of(task)).isEqualTo(MasterPhase.STANDS_IN);
    }

    @Test
    void readsTheRoundAnewWhereTheVerdictWasStoredBeforeItKeptTheReportKind() {
      state.putTask("a1", pending);
      reviews.write("a1", pending, masterReview().withKind(null).build(), "");
      TaskState task = state.task("a1").orElseThrow();
      when(facts.ownDiff(any())).thenReturn(Optional.of("abc123"));

      var carried = fingerprints.carried("a1", task, "in1");

      assertThat(carried).isEmpty();
    }

    @Test
    void readsTheRoundAnewWhenTheHumanSaidSomethingNewOverTheSameDiffAndKind() {
      when(facts.request(any())).thenReturn("Brief");
      when(facts.notes(any())).thenReturn("");
      when(facts.ownDiff(any())).thenReturn(Optional.of("abc123"));
      when(facts.humanSaid(any())).thenReturn(Optional.of(List.of("keep v2")));
      String read = fingerprints.inputs("ABC-1", pending).orElseThrow();
      state.putTask("a1", pending);
      reviews.write("a1", pending, masterReview().withInputs(read).build(), "");
      TaskState task = state.task("a1").orElseThrow();
      when(facts.humanSaid(any())).thenReturn(Optional.of(List.of("keep v2", "drop v1")));

      Optional<Writing> carried =
          fingerprints.carried("a1", task, fingerprints.inputs("ABC-1", task).orElseThrow());

      assertThat(carried).isEmpty();
    }

    @Test
    void readsTheRoundAnewWhenTheSessionsNotesChangedOverTheSameDiffAndKind() {
      when(facts.request(any())).thenReturn("Summary");
      when(facts.humanSaid(any())).thenReturn(Optional.of(List.of()));
      when(facts.ownDiff(any())).thenReturn(Optional.of("abc123"));
      when(facts.notes(any())).thenReturn("");
      String read = fingerprints.inputs("ABC-1", pending).orElseThrow();
      state.putTask("a1", pending);
      reviews.write("a1", pending, masterReview().withInputs(read).build(), "");
      TaskState task = state.task("a1").orElseThrow();
      when(facts.notes(any())).thenReturn("disputed: the guard is right");

      Optional<Writing> carried =
          fingerprints.carried("a1", task, fingerprints.inputs("ABC-1", task).orElseThrow());

      assertThat(carried).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(
        nullValues = "NONE",
        value = {
          "Summary: accept v3 calls, NONE, true",
          "accept v3 calls, accept v4 calls, false",
          "NONE, accept v3 calls, false"
        })
    void keepsVerdictOnlyWhileTheTicketItReadIsUnchangedOrRestartForgotIt(
        String ticketRead, String ticketNow, boolean expected) {
      when(facts.ticket("ABC-1")).thenReturn(Optional.ofNullable(ticketRead));
      when(facts.request(any())).thenReturn("Summary");
      when(facts.notes(any())).thenReturn("");
      when(facts.ownDiff(any())).thenReturn(Optional.of("abc123"));
      when(facts.humanSaid(any())).thenReturn(Optional.of(List.of()));
      state.putTask("a1", pending);
      reviews.write(
          "a1",
          pending,
          masterReview().withInputs(fingerprints.inputs("ABC-1", pending).orElseThrow()).build(),
          "");
      TaskState task = state.task("a1").orElseThrow();
      when(facts.ticket("ABC-1")).thenReturn(Optional.ofNullable(ticketNow));

      Optional<Writing> carried =
          fingerprints.carried("a1", task, fingerprints.inputs("ABC-1", task).orElseThrow());

      assertThat(carried.isPresent()).isEqualTo(expected);
    }
  }

  @Nested
  class HandBackKind {
    private TaskState handedBack;

    @BeforeEach
    void handBack() {
      handedBack =
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .standing(sb -> sb.report(AgentReport.NO_CHANGES).lastActiveAt(5_000))
              .ticket(tb -> tb.alias("a1"))
              .build();
      state.putTask("a1", handedBack);
      when(facts.ownDiff(any())).thenReturn(Optional.of("abc123"));
    }

    @Test
    void keepsNotReadyVerdictWhenTheSessionHandedBackTheSameOwnDiffAndKind() {
      var notReady =
          new Judgement(
              "",
              Verdict.NOT_READY,
              List.of(new Finding("Foo.java", "drops v2", "", "wrong", "", "missing")),
              "",
              List.of(),
              "",
              Press.NONE);
      reviews.write(
          "a1",
          handedBack,
          masterReview().withKind("NO_CHANGES").withJudgement(notReady).build(),
          "");
      TaskState task = state.task("a1").orElseThrow();

      var carried = fingerprints.carried("a1", task, "in1");

      assertThat(carried).isPresent();
      task = state.task("a1").orElseThrow();
      assertThat(reviews.of(task).orElseThrow().kind()).isEqualTo(ReviewKind.NOT_READY);
    }

    @Test
    void readsTheRoundAnewWhereTheStoredVerdictWasQuestion() {
      var question =
          new Judgement(
              "", Verdict.QUESTION, List.of(), "which branch?", List.of(), "", Press.NONE);
      reviews.write(
          "a1",
          handedBack,
          masterReview().withKind("NO_CHANGES").withJudgement(question).build(),
          "");
      TaskState task = state.task("a1").orElseThrow();

      var carried = fingerprints.carried("a1", task, "in1");

      assertThat(carried).isEmpty();
    }

    @Test
    void readsTheRoundAnewWhenTheHandBackIsOfAnotherKind() {
      reviews.write("a1", handedBack, masterReview().build(), "");
      TaskState task = state.task("a1").orElseThrow();

      var carried = fingerprints.carried("a1", task, "in1");

      assertThat(carried).isEmpty();
    }
  }
}
