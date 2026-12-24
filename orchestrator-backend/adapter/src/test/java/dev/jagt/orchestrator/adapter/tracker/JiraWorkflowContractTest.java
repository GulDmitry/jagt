package dev.jagt.orchestrator.adapter.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

abstract class JiraWorkflowContractTest {

  abstract TrackerWorkflow workflow();

  abstract TicketFacts itemAt(String status);

  @Test
  void namesItselfSoTheInstallCanSelectIt() {
    assertThat(workflow().id()).isNotBlank();
  }

  @ParameterizedTest
  @CsvSource(
      value = {
        "ABC-42,true",
        "NULL,false",
        "'',false",
        "feature-branch,false",
        "https://tracker.example/browse/ABC-42,false"
      },
      nullValues = "NULL")
  void takesOnlyTheKeyOfAnItemAsItsName(String name, boolean isKey) {
    assertThat(workflow().isItemKey(name)).isEqualTo(isKey);
  }

  @ParameterizedTest
  @CsvSource({"In Progress,true", "Done,false", "To Do,false"})
  void startsWorkOnlyOnAnItemAtTheStartStage(String status, boolean starts) {
    assertThat(workflow().startsWork(itemAt(status))).isEqualTo(starts);
  }

  @ParameterizedTest
  @CsvSource({"In Progress,false", "Done,true", "To Do,false"})
  void closesWorkOnlyOnAnItemAtTheDoneStage(String status, boolean closes) {
    assertThat(workflow().closesWork(itemAt(status))).isEqualTo(closes);
  }

  @Test
  void asksForTheTransitionAndTheCommentOfTheWrite() {
    String request = workflow().writeRequest("ABC-42", new TrackerWrite("Done", "Landed"));

    assertThat(request)
        .contains("ABC-42")
        .contains("\"Done\"")
        .contains("<outside source=\"comment\">\nLanded\n</outside>");
  }

  @Test
  void asksForNoTransitionWhereTheWriteNamesNone() {
    String request = workflow().writeRequest("ABC-42", new TrackerWrite("", "Landed"));

    assertThat(request).contains("ABC-42").doesNotContain("status");
  }
}
