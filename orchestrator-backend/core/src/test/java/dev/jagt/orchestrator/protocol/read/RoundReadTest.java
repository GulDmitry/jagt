package dev.jagt.orchestrator.protocol.read;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Premise;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Round;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RoundReadTest {

  @ParameterizedTest
  @CsvSource({
    "ready,READY",
    "' Not Ready ',NOT_READY",
    "question,QUESTION",
    "changes,UNREAD",
    "'',UNREAD"
  })
  void resolvesVerdictWordToItsTypeOrUnread(String word, Verdict expected) {
    assertThat(RoundRead.verdictOf(word)).isEqualTo(expected);
  }

  @Test
  void offersPressToDeciderAndToNoCheckerReading() {
    assertThat(RoundRead.schemaFor(Round.Reader.DECIDER).json()).contains("\"press\"");
    assertThat(RoundRead.schemaFor(Round.Reader.CHECKER).json()).doesNotContain("press");
  }

  @Test
  void readsBlankPressAsWordsAndAnyOtherAsTheMoveStripped() {
    assertThat(RoundRead.pressOf("  ")).isEqualTo(Press.NONE);
    assertThat(RoundRead.pressOf(" ship ")).isEqualTo(new Press.Move("ship"));
  }

  @Test
  void namesTheVerdictFieldWhereTheWordIsOutsideTheVocabulary() {
    Judgement unread = new Judgement("", Verdict.UNREAD, List.of(), "", List.of(), "", Press.NONE);

    assertThat(RoundRead.violations(AssistantCallKind.MASTER_REVIEW, unread))
        .extracting(Violation::field)
        .containsExactly("verdict");
  }

  @Test
  void closesUnreadJudgementAsFailedNamingTheCause() {
    Judgement unread = new Judgement("", Verdict.UNREAD, List.of(), "", List.of(), "", Press.NONE);

    Judgement closed = RoundRead.closed(AssistantCallKind.MASTER_REVIEW, unread);

    assertThat(closed.failure()).contains("verdict");
    assertThat(closed.verdict()).isEqualTo(Verdict.NOT_READY);
  }

  @Test
  void keepsReadJudgementAsItIs() {
    Judgement ready = new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);

    assertThat(RoundRead.closed(AssistantCallKind.MASTER_REVIEW, ready)).isSameAs(ready);
  }

  @Test
  void refusesAMasterReadyBesideAStoppingFindingNamingTheVerdict() {
    Finding blocking =
        new Finding("A.java", "it leaks", "leaked abstraction", "blocking", "m", "scope");
    Judgement ready =
        new Judgement("", Verdict.READY, List.of(blocking), "", List.of(), "", Press.NONE);

    assertThat(RoundRead.violations(AssistantCallKind.MASTER_REVIEW, ready))
        .extracting(Violation::field)
        .containsExactly("verdict");
  }

  @Test
  void holdsAnotherReaderToTheVocabularyAlone() {
    Finding blocking = new Finding("A.java", "it leaks", "", "blocking", "m", "scope");
    Judgement ready =
        new Judgement("", Verdict.READY, List.of(blocking), "", List.of(), "", Press.NONE);

    assertThat(RoundRead.violations(AssistantCallKind.REVIEW_SWEEP, ready)).isEmpty();
  }

  @Test
  void holdsAMastersStopAnswerToTheVocabularyAlone() {
    Finding lift = new Finding("", "lift: the work moved", "", "noise", "", "behaviour");
    Judgement ready =
        new Judgement(
            "",
            Verdict.READY,
            List.of(lift),
            "",
            List.of(new Premise("moved", "")),
            "",
            Press.NONE);

    assertThat(RoundRead.violations(AssistantCallKind.MASTER_STOP, ready)).isEmpty();
  }
}
