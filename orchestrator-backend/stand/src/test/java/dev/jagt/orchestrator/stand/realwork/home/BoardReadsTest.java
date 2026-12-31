package dev.jagt.orchestrator.stand.realwork.home;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class BoardReadsTest {

  @Test
  void linesNameEachTasksStatusStepsAndStop() {
    String json =
        """
        {"tasks": {
          "abc-42": {"status": "STOPPED",
            "history": [{"status": "NEW", "origin": "TRACKER"}, {"status": "STOPPED", "origin": "JAGT"}],
            "stop": {"trigger": "ROUNDS"}},
          "abc-41": {"status": "REVIEW_PENDING", "history": []}}}
        """;

    BoardReads reads = new BoardReads(JsonMapper.builder().build().readTree(json));

    assertThat(reads.lines())
        .containsExactly(
            "task abc-41: REVIEW_PENDING",
            "task abc-41 steps: none",
            "task abc-42: STOPPED",
            "task abc-42 steps: NEW by TRACKER, STOPPED by JAGT",
            "task abc-42 stop: ROUNDS");
  }

  @Test
  @Tag("scenario:stand-engines/the-session-reports-before-the-approval-is-written")
  void linesNameThePlanGateOfEachTaskHoldingOne() {
    String json =
        """
        {"tasks": {"abc-42": {"status": "REVIEW_PENDING", "planGate": "OPEN", "history": []}}}
        """;

    BoardReads reads = new BoardReads(JsonMapper.builder().build().readTree(json));

    assertThat(reads.lines())
        .containsExactly(
            "task abc-42: REVIEW_PENDING",
            "task abc-42 steps: none",
            "task abc-42 plan gate: OPEN");
  }

  @Test
  @Tag("scenario:stand-engines/a-role-s-report-is-listed")
  void documentsNameEachTasksListedDocumentInOrder() {
    String json =
        """
        {"tasks": {"abc-42": {"status": "REVIEW_PENDING"}, "abc-43": {"status": "NEW"}}}
        """;

    BoardReads reads = new BoardReads(JsonMapper.builder().build().readTree(json));

    assertThat(
            reads.documents(task ->
                Map.of("abc-42", "[\"plan.md\",\"acceptance-report.md\"]")
                    .getOrDefault(task, "[]")))
        .containsExactly(
            "task abc-42 artifacts: plan.md, acceptance-report.md", "task abc-43 artifacts: none");
  }

  @Test
  void linesSayTheBoardHoldsNoTask() {
    BoardReads reads = new BoardReads(JsonMapper.builder().build().readTree("{\"tasks\": {}}"));

    assertThat(reads.lines()).containsExactly("no task on the board");
  }
}
