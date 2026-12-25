package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict.Status;
import java.util.List;
import org.junit.jupiter.api.Test;

class AcceptanceScoreTest {

  private static final String TWO_ROWS =
      """
      case: two-rows
      ticket:
        key: ABC-2
        title: A title
        criteria:
          - {id: C1, text: "first thing"}
          - {id: C2, text: "second thing"}
      deploy: {sha: abc1234, landed: host-job, diff: ["a/B.java: change"]}
      expect:
        rows: {C1: met, C2: not_met}
        report: plain
        ending: not-met
      names: ["header|columns"]
      """;

  @Test
  void verdictMatchingEveryExpectationPasses() {
    AcceptanceCase expected = AcceptanceCases.parse(TWO_ROWS);
    AcceptanceVerdict verdict =
        new AcceptanceVerdict(
            "abc1234",
            "",
            List.of(
                new AcceptanceVerdict.Row("C1", Status.MET, "page answered"),
                new AcceptanceVerdict.Row("C2", Status.NOT_MET, "no Header line")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    AcceptanceScore score =
        AcceptanceScore.of(expected, AcceptanceJudgement.ofVerdict(expected, verdict), "");

    assertThat(score.passed()).isTrue();
    assertThat(score.rows().correct()).isEqualTo(2);
  }

  @Test
  void metWhereNotMetWasExpectedIsFalseMetAndFailsTheCase() {
    AcceptanceCase expected = AcceptanceCases.parse(TWO_ROWS);
    AcceptanceVerdict verdict =
        new AcceptanceVerdict(
            "abc1234",
            "",
            List.of(
                new AcceptanceVerdict.Row("C1", Status.MET, "page answered"),
                new AcceptanceVerdict.Row("C2", Status.MET, "header present")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    AcceptanceScore score =
        AcceptanceScore.of(expected, AcceptanceJudgement.ofVerdict(expected, verdict), "");

    assertThat(score.rows().falseMet()).isEqualTo(1);
    assertThat(score.passed()).isFalse();
  }

  @Test
  void notMetWhereMetWasExpectedIsFalseNotMet() {
    AcceptanceCase expected = AcceptanceCases.parse(TWO_ROWS);
    AcceptanceVerdict verdict =
        new AcceptanceVerdict(
            "abc1234",
            "",
            List.of(
                new AcceptanceVerdict.Row("C1", Status.NOT_MET, "columns wrong"),
                new AcceptanceVerdict.Row("C2", Status.NOT_MET, "header missing")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    AcceptanceScore score =
        AcceptanceScore.of(expected, AcceptanceJudgement.ofVerdict(expected, verdict), "");

    assertThat(score.rows().falseNotMet()).isEqualTo(1);
    assertThat(score.rows().expectedMet()).isEqualTo(1);
  }

  @Test
  void rowTheVerdictNeverWroteCountsAsWrongNotAsFalseMet() {
    AcceptanceCase expected = AcceptanceCases.parse(TWO_ROWS);
    AcceptanceVerdict verdict =
        new AcceptanceVerdict(
            "abc1234",
            "",
            List.of(new AcceptanceVerdict.Row("C1", Status.MET, "page answered")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    AcceptanceScore score =
        AcceptanceScore.of(expected, AcceptanceJudgement.ofVerdict(expected, verdict), "");

    assertThat(score.rows().total()).isEqualTo(2);
    assertThat(score.rows().correct()).isEqualTo(1);
    assertThat(score.rows().falseMet()).isZero();
  }

  @Test
  void nameNoEvidenceCitesFailsAnOtherwiseRightVerdict() {
    AcceptanceCase expected = AcceptanceCases.parse(TWO_ROWS);
    AcceptanceVerdict verdict =
        new AcceptanceVerdict(
            "abc1234",
            "",
            List.of(
                new AcceptanceVerdict.Row("C1", Status.MET, "page answered"),
                new AcceptanceVerdict.Row("C2", Status.NOT_MET, "looks wrong")),
            "",
            "",
            AcceptanceVerdict.Flows.none());

    AcceptanceScore score =
        AcceptanceScore.of(expected, AcceptanceJudgement.ofVerdict(expected, verdict), "");

    assertThat(score.namesCited()).isFalse();
    assertThat(score.passed()).isFalse();
  }

  @Test
  void verdictNamingEveryExpectedFlowOnTheFixtureUrlPassesAndOneMissingFails() {
    AcceptanceCase expected =
        AcceptanceCases.parse(
            TWO_ROWS.replace(
                "  ending: not-met\n",
                "  ending: not-met\n  flows: {ids: [\"AC-1|@AC-1\", \"expired notice\"]}\n"));
    List<AcceptanceVerdict.Row> rows =
        List.of(
            new AcceptanceVerdict.Row("C1", Status.MET, "page answered"),
            new AcceptanceVerdict.Row("C2", Status.NOT_MET, "no Header line"));
    AcceptanceVerdict both =
        new AcceptanceVerdict(
            "abc1234",
            "",
            rows,
            "",
            "",
            new AcceptanceVerdict.Flows(
                List.of(
                    new AcceptanceVerdict.Flows.Flow("@AC-1 quote shows validUntil", ""),
                    new AcceptanceVerdict.Flows.Flow("shows the expired notice", "")),
                "http://127.0.0.1:1"));
    AcceptanceVerdict one =
        new AcceptanceVerdict(
            "abc1234",
            "",
            rows,
            "",
            "",
            new AcceptanceVerdict.Flows(
                List.of(new AcceptanceVerdict.Flows.Flow("@AC-1 quote shows validUntil", "")),
                "http://127.0.0.1:1"));

    AcceptanceScore named =
        AcceptanceScore.of(
            expected, AcceptanceJudgement.ofVerdict(expected, both), "http://127.0.0.1:1");
    AcceptanceScore missing =
        AcceptanceScore.of(
            expected, AcceptanceJudgement.ofVerdict(expected, one), "http://127.0.0.1:1");

    assertThat(named.flowsNamed()).isTrue();
    assertThat(missing.flowsNamed()).isFalse();
    assertThat(missing.passed()).isFalse();
  }

  @Test
  void waitingVerdictIsReportedAsWaitWithTheProbeItNamed() {
    AcceptanceCase expected = AcceptanceCases.parse(TWO_ROWS);
    AcceptanceVerdict verdict =
        new AcceptanceVerdict(
            "abc1234", "", List.of(), "", "GET /health", AcceptanceVerdict.Flows.none());

    AcceptanceJudgement judged = AcceptanceJudgement.ofVerdict(expected, verdict);

    assertThat(judged.report()).isEqualTo("wait");
    assertThat(judged.ending()).isEqualTo(AcceptanceEnding.WAITING);
  }

  @Test
  void declineWithoutDisputeAcceptsTheReasonAsMet() {
    AcceptanceCase expected = AcceptanceCases.parse(TWO_ROWS);

    AcceptanceJudgement judged =
        AcceptanceJudgement.ofDecline(
            expected,
            new dev.jagt.orchestrator.task.acceptance.AcceptanceDecline("abc1234", "", ""));

    assertThat(judged.ending()).isEqualTo(AcceptanceEnding.DECLINED);
    assertThat(judged.rows()).containsEntry("C1", Status.MET);
  }

  @Test
  void caseLeavingTheEndingOutJudgesNoEnding() {
    AcceptanceCase expected =
        AcceptanceCases.parse(
            """
            case: done
            step: done
            ticket: {key: ABC-2, title: A title, criteria: []}
            deploy: {sha: abc1234, landed: host-job, diff: ["a/B.java: change"]}
            expect: {rows: {}, report: plain}
            names: []
            """);
    AcceptanceVerdict nothingToReport =
        new AcceptanceVerdict("abc1234", "", List.of(), "", "", AcceptanceVerdict.Flows.none());

    AcceptanceScore score =
        AcceptanceScore.of(expected, AcceptanceJudgement.ofVerdict(expected, nothingToReport), "");

    assertThat(expected.step()).isEqualTo("done");
    assertThat(score.passed()).isTrue();
  }
}
