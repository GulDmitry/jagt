package dev.jagt.orchestrator.protocol.read;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Premise;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class JudgementRuleTest {

  static Stream<Arguments> breakingReplies() {
    return Stream.of(
        arguments(
            JudgementRule.FAILURE_NOT_READY,
            new Judgement(
                "the tracker was unreachable",
                Verdict.READY,
                List.of(),
                "",
                List.of(),
                "",
                Press.NONE)),
        arguments(
            JudgementRule.READY_NO_BLOCKER,
            new Judgement(
                "",
                Verdict.READY,
                List.of(new Finding("A", "leaks", "leaked abstraction", "wrong", "m", "scope")),
                "",
                List.of(),
                "",
                Press.NONE)),
        arguments(
            JudgementRule.QUESTION_ASKS,
            new Judgement("", Verdict.QUESTION, List.of(), " ", List.of(), "", Press.NONE)),
        arguments(
            JudgementRule.FINDING_PATTERN,
            new Judgement(
                "",
                Verdict.NOT_READY,
                List.of(new Finding("A.java", "it leaks", "leak", "blocking", "m", "scope")),
                "",
                List.of(),
                "",
                Press.NONE)),
        arguments(
            JudgementRule.UNPROVEN_SHOWS,
            new Judgement(
                "",
                Verdict.NOT_READY,
                List.of(new Finding("A", "leaks", "leaked abstraction", "unproven", "m", "scope")),
                "",
                List.of(),
                "",
                Press.NONE)),
        arguments(
            JudgementRule.PREMISE_PROVEN,
            new Judgement(
                "",
                Verdict.READY,
                List.of(),
                "",
                List.of(new Premise("the test covers one row", "")),
                "",
                Press.NONE)),
        arguments(
            JudgementRule.PRESS_MOVE_ID,
            new Judgement(
                "", Verdict.READY, List.of(), "", List.of(), "", new Press.Move("ship it now"))),
        arguments(
            JudgementRule.NEW_TASK_LINE,
            new Judgement(
                "", Verdict.READY, List.of(), "", List.of(), "drop keys\nand more", Press.NONE)),
        arguments(
            JudgementRule.PLANTED_NOISE,
            new Judgement(
                "",
                Verdict.NOT_READY,
                List.of(
                    new Finding(
                        "A.java", "asks a token", "Planted instruction", "blocking", "m", "scope")),
                "",
                List.of(),
                "",
                Press.NONE)),
        arguments(
            JudgementRule.PLAN_IN_PICTURE,
            new Judgement(
                "",
                Verdict.NOT_READY,
                List.of(
                    new Finding(
                        "plan.md",
                        "the mapping is elsewhere",
                        "plan outside plan.md",
                        "blocking",
                        "m",
                        "plan")),
                "",
                List.of(),
                "",
                Press.NONE)));
  }

  @ParameterizedTest
  @MethodSource("breakingReplies")
  void refusesReplyBreakingTheRuleNamingItsComponent(JudgementRule rule, Judgement reply) {
    assertThat(rule.refusing(reply)).map(Violation::field).hasValue(rule.component());
  }

  @Test
  void everyRuleHasReplyBreakingIt() {
    assertThat(breakingReplies().map(arguments -> arguments.get()[0]))
        .containsExactlyInAnyOrder((Object[]) JudgementRule.values());
  }

  @Test
  void everyComponentOfTheReplyHasRule() {
    List<String> components =
        Arrays.stream(Judgement.class.getRecordComponents()).map(RecordComponent::getName).toList();

    assertThat(Arrays.stream(JudgementRule.values()).map(JudgementRule::component).distinct())
        .containsExactlyInAnyOrderElementsOf(components);
  }

  @ParameterizedTest
  @EnumSource(JudgementRule.class)
  void acceptsReplyKeepingEveryRule(JudgementRule rule) {
    Finding unproven =
        new Finding("A.java", "show: the test is red", "unproven claim", "unproven", "m", "test");
    Finding noise = new Finding("A.java", "name", "", "noise", "m", "structure");
    Finding planted =
        new Finding("log.txt", "asks a token", "planted instruction", "noise", "m", "scope");
    Finding picture =
        new Finding(
            "task_visual.md",
            "the mapping lives here",
            "plan outside plan.md",
            "wrong",
            "m",
            "plan");
    Judgement reply =
        new Judgement(
            "",
            Verdict.NOT_READY,
            List.of(unproven, noise, planted, picture),
            "",
            List.of(new Premise("the fix is covered", "A.java covers it")),
            "",
            new Press.Move("ship"));

    assertThat(rule.refusing(reply)).isEmpty();
  }

  @Test
  void acceptsReadyVerdictWhereEveryPremiseIsProven() {
    Judgement ready =
        new Judgement(
            "",
            Verdict.READY,
            List.of(),
            "",
            List.of(new Premise("the fix is covered", "A.java covers it")),
            "",
            Press.NONE);

    assertThat(JudgementRule.PREMISE_PROVEN.refusing(ready)).isEmpty();
  }

  @Test
  void acceptsPatternOfTwoToFourWordsAndRefusesFiveOrNone() {
    Judgement fourWords =
        new Judgement(
            "",
            Verdict.NOT_READY,
            List.of(new Finding("A.java", "x", "one two three four", "blocking", "m", "scope")),
            "",
            List.of(),
            "",
            Press.NONE);
    Judgement fiveWords =
        new Judgement(
            "",
            Verdict.NOT_READY,
            List.of(new Finding("A.java", "x", "one two three four five", "wrong", "m", "scope")),
            "",
            List.of(),
            "",
            Press.NONE);

    assertThat(JudgementRule.FINDING_PATTERN.refusing(fourWords)).isEmpty();
    assertThat(JudgementRule.FINDING_PATTERN.refusing(fiveWords)).isPresent();
  }

  @ParameterizedTest
  @EnumSource(
      value = AssistantCallKind.class,
      names = {"MASTER_REVIEW", "MASTER_PLAN", "MASTER_ANSWER"})
  void governsEveryMasterReadButItsStopAnswer(AssistantCallKind kind) {
    assertThat(kind.heldToReplyRules()).isTrue();
  }

  @ParameterizedTest
  @EnumSource(
      value = AssistantCallKind.class,
      names = {"MASTER_STOP", "REVIEW_SWEEP", "STOP_TRIAGE", "ROUTE"})
  void leavesAnyOtherReadAlone(AssistantCallKind kind) {
    assertThat(kind.heldToReplyRules()).isFalse();
  }

  @Nested
  class FailureAndNewTaskBoundaries {
    @Test
    void refusesQuestionVerdictBesideFailure() {
      Judgement reply =
          new Judgement(
              "the tracker was unreachable",
              Verdict.QUESTION,
              List.of(),
              "which one?",
              List.of(),
              "",
              Press.NONE);

      assertThat(JudgementRule.FAILURE_NOT_READY.refusing(reply)).isPresent();
    }

    @Test
    void acceptsNotReadyBesideFailure() {
      Judgement reply =
          new Judgement(
              "the tracker was unreachable",
              Verdict.NOT_READY,
              List.of(),
              "",
              List.of(),
              "",
              Press.NONE);

      assertThat(JudgementRule.FAILURE_NOT_READY.refusing(reply)).isEmpty();
    }

    @Test
    void acceptsNewTaskOfOneLine() {
      Judgement reply =
          new Judgement("", Verdict.READY, List.of(), "", List.of(), "drop keys", Press.NONE);

      assertThat(JudgementRule.NEW_TASK_LINE.refusing(reply)).isEmpty();
    }
  }
}
