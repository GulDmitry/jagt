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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class MasterReplyRuleTest {

  static Stream<Arguments> breakingReplies() {
    return Stream.of(
        arguments(
            MasterReplyRule.FAILURE_ANSWERS_NOT_READY,
            new Judgement(
                "the tracker was unreachable",
                Verdict.READY,
                List.of(),
                "",
                List.of(),
                "",
                Press.NONE)),
        arguments(
            MasterReplyRule.READY_HOLDS_NOTHING_THAT_STOPS,
            new Judgement(
                "",
                Verdict.READY,
                List.of(new Finding("A", "leaks", "leaked abstraction", "wrong", "m", "scope")),
                "",
                List.of(),
                "",
                Press.NONE)),
        arguments(
            MasterReplyRule.QUESTION_ASKS,
            new Judgement("", Verdict.QUESTION, List.of(), " ", List.of(), "", Press.NONE)),
        arguments(
            MasterReplyRule.STOPPING_FINDING_NAMES_ITS_PATTERN,
            new Judgement(
                "",
                Verdict.NOT_READY,
                List.of(new Finding("A.java", "it leaks", "leak", "blocking", "m", "scope")),
                "",
                List.of(),
                "",
                Press.NONE)),
        arguments(
            MasterReplyRule.UNPROVEN_FINDING_ASKS_TO_SHOW,
            new Judgement(
                "",
                Verdict.NOT_READY,
                List.of(new Finding("A", "leaks", "leaked abstraction", "unproven", "m", "scope")),
                "",
                List.of(),
                "",
                Press.NONE)),
        arguments(
            MasterReplyRule.READY_PREMISE_IS_PROVEN,
            new Judgement(
                "",
                Verdict.READY,
                List.of(),
                "",
                List.of(new Premise("the test covers one row", "")),
                "",
                Press.NONE)),
        arguments(
            MasterReplyRule.PRESS_IS_ONE_MOVE_ID,
            new Judgement(
                "", Verdict.READY, List.of(), "", List.of(), "", new Press.Move("ship it now"))),
        arguments(
            MasterReplyRule.NEW_TASK_IS_ONE_LINE,
            new Judgement(
                "", Verdict.READY, List.of(), "", List.of(), "drop keys\nand more", Press.NONE)));
  }

  @ParameterizedTest
  @MethodSource("breakingReplies")
  void refusesAReplyBreakingTheRuleNamingItsComponent(MasterReplyRule rule, Judgement reply) {
    assertThat(rule.refusing(reply)).map(Violation::field).hasValue(rule.component());
  }

  @Test
  void everyRuleHasAReplyBreakingIt() {
    assertThat(breakingReplies().map(arguments -> arguments.get()[0]))
        .containsExactlyInAnyOrder((Object[]) MasterReplyRule.values());
  }

  @Test
  void everyComponentOfTheReplyHasARule() {
    List<String> components =
        Arrays.stream(Judgement.class.getRecordComponents()).map(RecordComponent::getName).toList();

    assertThat(Arrays.stream(MasterReplyRule.values()).map(MasterReplyRule::component).distinct())
        .containsExactlyInAnyOrderElementsOf(components);
  }

  @ParameterizedTest
  @EnumSource(MasterReplyRule.class)
  void acceptsAReplyKeepingEveryRule(MasterReplyRule rule) {
    Finding unproven =
        new Finding("A.java", "show: the test is red", "unproven claim", "unproven", "m", "test");
    Finding noise = new Finding("A.java", "name", "", "noise", "m", "structure");
    Judgement reply =
        new Judgement(
            "",
            Verdict.NOT_READY,
            List.of(unproven, noise),
            "",
            List.of(new Premise("the fix is covered", "A.java:12")),
            "",
            new Press.Move("ship"));

    assertThat(rule.refusing(reply)).isEmpty();
  }

  @Test
  void acceptsAPatternOfTwoToFourWordsAndRefusesFiveOrNone() {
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

    assertThat(MasterReplyRule.STOPPING_FINDING_NAMES_ITS_PATTERN.refusing(fourWords)).isEmpty();
    assertThat(MasterReplyRule.STOPPING_FINDING_NAMES_ITS_PATTERN.refusing(fiveWords)).isPresent();
  }

  @ParameterizedTest
  @EnumSource(
      value = AssistantCallKind.class,
      names = {"MASTER_REVIEW", "MASTER_PLAN", "MASTER_ANSWER"})
  void governsEveryMasterReadButItsStopAnswer(AssistantCallKind kind) {
    assertThat(MasterReplyRule.governs(kind)).isTrue();
  }

  @ParameterizedTest
  @EnumSource(
      value = AssistantCallKind.class,
      names = {"MASTER_STOP", "REVIEW_SWEEP", "STOP_TRIAGE", "ROUTE"})
  void leavesAnyOtherReadAlone(AssistantCallKind kind) {
    assertThat(MasterReplyRule.governs(kind)).isFalse();
  }
}
