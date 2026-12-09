package dev.jagt.orchestrator.job.verdict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterAnswersDecidedTest {

  @TempDir private Path root;

  private FakeMasterVerdictWorld world;

  @BeforeEach
  void setUp() throws Exception {
    world = new FakeMasterVerdictWorld(root);
  }

  @Test
  void relaysNoAnswerTextWhereTheAnswerIsMovePressedByTheMaster() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world.shipPressYields(MasterAnswerPress.Result.PRESSED);

    boolean decided = world.decidesToShip(Optional.of("tree"));

    assertThat(decided).isTrue();
    verify(world.getSessions(), never()).writeTaskContext(eq("ABC-1"), anyString());
    verify(world.getSessions(), never()).relayUnder(eq("ABC-1"), anyString());
    verify(world.getDecisions()).record(eq(world.getReviewPending()), contains("pressed ship"));
    verify(world.getDecisions()).answered(world.getReviewPending());
  }

  @Test
  void standsOnTheTreeTheAnswerPressReads() {
    when(world.getAnswerPress().standing(world.getReviewPending())).thenReturn(Optional.of("tree"));

    Optional<String> standing = world.getAnswers().standing(world.getReviewPending());

    assertThat(standing).contains("tree");
  }

  @Test
  void relaysTheAnswerTextWhereTheAnswerIsNoMoveTheMasterHolds() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world.shipPressYields(MasterAnswerPress.Result.WORDS);

    boolean decided = world.decidesToShip(Optional.of("tree"));

    assertThat(decided).isTrue();
    verify(world.getSessions()).writeTaskContext(eq("ABC-1"), contains("ship it"));
  }

  @Test
  void keepsTheQuestionForTheHumanWhereTheMoveTheMasterHoldsWasRefused() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    world.shipPressYields(MasterAnswerPress.Result.REFUSED);

    boolean decided = world.decidesToShip(Optional.of("tree"));

    assertThat(decided).isFalse();
    verify(world.getSessions(), never()).writeTaskContext(eq("ABC-1"), anyString());
  }

  @Test
  void tellsTheSessionTheInstructionOfStopTheMasterLiftedAndLeavesItAtWork() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());

    boolean told =
        world
            .getAnswers()
            .stopReturned("ABC-1", world.getReviewPending(), "fix the fixture, not the test");

    assertThat(told).isTrue();
    verify(world.getSessions())
        .writeTaskContext(eq("ABC-1"), contains("fix the fixture, not the test"));
    assertThat(world.getState().task("ABC-1").orElseThrow().standing().status())
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void reportsAnAnswerCountOverTheTreeAsTheDecisionsHoldIt() throws Exception {
    world.getState().putTask("ABC-1", world.getReviewPending());
    doReturn(3).when(world.getDecisions()).answersOverThisTree(world.getReviewPending());

    assertThat(world.getAnswers().answersOverThisTree(world.getReviewPending())).isEqualTo(3);
  }
}
