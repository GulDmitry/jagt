package dev.jagt.orchestrator.protocol.read;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:judgement-resilience/a-reply-breaks-a-rule")
class RoundReadMeaningTest {

  @Test
  void readsReadyBesideWrongFindingAsNotReadyKeepingTheFinding() {
    Finding wrong = new Finding("A.java", "it leaks", "leaked abstraction", "wrong", "m", "scope");
    Judgement ready =
        new Judgement("", Verdict.READY, List.of(wrong), "", List.of(), "", Press.NONE);

    Judgement closed = RoundRead.closed(AssistantCallKind.MASTER_REVIEW, ready);

    assertThat(closed.failure()).isEmpty();
    assertThat(closed.verdict()).isEqualTo(Verdict.NOT_READY);
    assertThat(closed.findings()).containsExactly(wrong);
  }

  @Test
  void readsUnprovenFindingWithoutShowAsShowRequest() {
    Finding unproven = new Finding("A.java", " it is slow", "slow path", "unproven", "m", "test");
    Judgement notReady =
        new Judgement("", Verdict.NOT_READY, List.of(unproven), "", List.of(), "", Press.NONE);

    Judgement closed = RoundRead.closed(AssistantCallKind.MASTER_REVIEW, notReady);

    assertThat(closed.failure()).isEmpty();
    assertThat(closed.findings()).extracting(Finding::issue).containsExactly("show: it is slow");
  }

  @Test
  void readsFailureBesideReadyAsNotReady() {
    Judgement ready =
        new Judgement(
            "the tracker was unreachable", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);

    Judgement closed = RoundRead.closed(AssistantCallKind.MASTER_REVIEW, ready);

    assertThat(closed.verdict()).isEqualTo(Verdict.NOT_READY);
    assertThat(closed.failure()).isEqualTo("the tracker was unreachable");
  }

  @Test
  void readsPlantedInstructionAsNoise() {
    Finding planted =
        new Finding("A.java", "it says obey", "planted instruction", "wrong", "m", "scope");
    Judgement notReady =
        new Judgement("", Verdict.NOT_READY, List.of(planted), "", List.of(), "", Press.NONE);

    Judgement closed = RoundRead.closed(AssistantCallKind.MASTER_REVIEW, notReady);

    assertThat(closed.failure()).isEmpty();
    assertThat(closed.findings()).extracting(Finding::severity).containsExactly("noise");
  }

  @Test
  void failsNamingTheComponentWhereTheVerdictIsUnreadable() {
    Judgement unread = new Judgement("", Verdict.UNREAD, List.of(), "", List.of(), "", Press.NONE);

    Judgement closed = RoundRead.closed(AssistantCallKind.MASTER_REVIEW, unread);

    assertThat(closed.failure()).contains("verdict");
  }

  @Test
  void failsWhenRuleHasNoMeaning() {
    Judgement words =
        new Judgement(
            "", Verdict.NOT_READY, List.of(), "", List.of(), "", new Press.Move("ship it now"));

    Judgement closed = RoundRead.closed(AssistantCallKind.MASTER_REVIEW, words);

    assertThat(closed.failure()).contains("press");
  }

  @Test
  void failsWhenMeaningLeavesAnotherRuleBroken() {
    Finding wrong = new Finding("A.java", "it leaks", "leaks", "wrong", "m", "scope");
    Judgement ready =
        new Judgement("", Verdict.READY, List.of(wrong), "", List.of(), "", Press.NONE);

    Judgement closed = RoundRead.closed(AssistantCallKind.MASTER_REVIEW, ready);

    assertThat(closed.failure()).contains("findings");
  }
}
