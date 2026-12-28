package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.master.MasterReaction.Cause;
import dev.jagt.orchestrator.service.master.MasterReaction.Heard;
import dev.jagt.orchestrator.service.master.MasterReaction.Holder;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Stage;
import dev.jagt.orchestrator.service.master.MasterReaction.Standing;
import dev.jagt.orchestrator.service.master.MasterReaction.Withheld;
import dev.jagt.orchestrator.task.master.MasterRight;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MasterReactionAskedTest {

  private static final Holder ALL = new Holder(true, true, false, true);
  private static final Standing FRESH = new Standing(false, true, false, Withheld.NONE, 0);

  @Test
  void answersSessionQuestionOnRound() {
    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.ROUND, ALL, FRESH);

    assertThat(reaction).isEqualTo(new Reaction.Ask(false));
  }

  @ParameterizedTest
  @EnumSource(
      value = Withheld.class,
      names = {"REPOSITORY", "PLAN_GATE"})
  void leavesQuestionAnotherRightHoldsToTheHuman(Withheld withheld) {
    Standing standing = new Standing(false, true, false, withheld, 0);

    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.ROUND, ALL, standing);

    assertThat(reaction).isEqualTo(new Reaction.LeaveToHuman(Cause.WITHHELD, withheld.cause()));
  }

  @Test
  void stopsUnownedNamingTheAnswerRightWhereQuestionHasNoText() {
    Standing standing = new Standing(false, true, false, Withheld.NO_TEXT, 0);

    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.ROUND, ALL, standing);

    assertThat(reaction)
        .isEqualTo(new Reaction.StopUnowned(MasterRight.ANSWER, "a question with no text"));
  }

  @Test
  void stopsUnownedNamingTheAnswerRightWhereQuestionAsksForPermission() {
    Standing standing = new Standing(false, true, false, Withheld.PERMISSION, 0);

    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.ROUND, ALL, standing);

    assertThat(reaction)
        .isEqualTo(
            new Reaction.StopUnowned(MasterRight.ANSWER, "a permission only the human grants"));
  }

  @Test
  void leavesPlanQuestionToThePlanReviewWhenNothingIsWithheld() {
    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.PLAN, ALL, FRESH);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }

  @Test
  void waitsOnQuestionAlreadyAsked() {
    Standing asked = new Standing(true, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.ROUND, ALL, asked);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }

  @Test
  void answersNothingWhereTheHumanKeepsAnswers() {
    Holder noAnswers = new Holder(true, true, false, false);

    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.ROUND, noAnswers, FRESH);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }

  @Test
  void changesTheApproachAfterThreeAnswersOverOneTree() {
    Standing standing = new Standing(false, true, false, Withheld.NONE, 3);

    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.ROUND, ALL, standing);

    assertThat(reaction).isEqualTo(new Reaction.Ask(true));
  }

  @Test
  void keepsTheApproachAfterTwoAnswersOverOneTree() {
    Standing standing = new Standing(false, true, false, Withheld.NONE, 2);

    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.ROUND, ALL, standing);

    assertThat(reaction).isEqualTo(new Reaction.Ask(false));
  }

  @Test
  void stopsUnownedNamingTheAnswerRightAtTheNinthAnswerOverOneTree() {
    Standing standing = new Standing(false, true, false, Withheld.NONE, 9);

    Reaction reaction = MasterReaction.react(Heard.ASKED, Stage.ROUND, ALL, standing);

    assertThat(reaction)
        .isEqualTo(
            new Reaction.StopUnowned(MasterRight.ANSWER, "answers over a tree nothing changed in"));
  }
}
