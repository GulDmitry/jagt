package dev.jagt.orchestrator.adapter.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import org.junit.jupiter.api.Test;

class NoTrackerWorkflowTest {

  private final NoTrackerWorkflow workflow = new NoTrackerWorkflow();
  private final TicketFacts item =
      TicketFacts.defaults()
          .withExists(true)
          .withKey("ABC-42")
          .withTrackerStatus("In Progress")
          .withAssignee("jdoe");

  @Test
  void asksForNoItemsBecauseNothingArrivesUnasked() {
    assertThat(workflow.candidateQuery()).isEmpty();
  }

  @Test
  void startsNoWorkOnAnyItem() {
    assertThat(workflow.startsWork(item)).isFalse();
  }

  @Test
  void closesNoWorkOnAnyItem() {
    assertThat(workflow.closesWork(item)).isFalse();
  }

  @Test
  void phrasesTheWriteInGenericWordsWhereTheTrackerHasNoWordsOfItsOwn() {

    String request = workflow.writeRequest("ABC-42", new TrackerWrite("Done", "Landed"));

    assertThat(request)
        .startsWith("Change the work item ABC-42 with the matching tracker MCP tool.")
        .contains("Move it to the status \"Done\".")
        .contains("<outside source=\"comment\">\nLanded\n</outside>");
  }

  @Test
  void namesItselfNoneSoTheInstallCanSelectIt() {
    assertThat(workflow.id()).isEqualTo("none");
  }

  @Test
  void takesNoNameForAnItemSinceThereIsNoTrackerToAsk() {
    assertThat(workflow.isItemKey("ABC-42")).isFalse();
  }
}
