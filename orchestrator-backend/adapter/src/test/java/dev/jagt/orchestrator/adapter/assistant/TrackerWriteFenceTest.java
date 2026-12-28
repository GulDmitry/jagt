package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TrackerWriteFenceTest {

  @Test
  void namesTheCommentAndTransitionToolsOfTheServerWithItsNameAsTheCliSpellsIt() {
    assertThat(TrackerWriteFence.allowedOf("plugin:acme:jira"))
        .containsExactly(
            "mcp__plugin_acme_jira__*comment*",
            "mcp__plugin_acme_jira__*Comment*",
            "mcp__plugin_acme_jira__*transition*",
            "mcp__plugin_acme_jira__*Transition*");
  }

  @Test
  void refusesEveryWriteVerbOfTicketReadByName() {
    assertThat(
            TrackerWriteFence.refusedFor(AssistantCallKind.TICKET_READ, ReadOnlyTools.MCP_WRITES))
        .isEqualTo(ReadOnlyTools.MCP_WRITES);
  }

  @Test
  @Tag("scenario:notification-routing/a-listed-server-acts")
  void refusesNoWriteVerbOfChannelDeliveryByName() {
    assertThat(
            TrackerWriteFence.refusedFor(
                AssistantCallKind.CHANNEL_DELIVERY, ReadOnlyTools.MCP_WRITES))
        .isEmpty();
  }

  @Test
  @Tag("scenario:tracker-events/the-write-tool-is-fenced")
  void letsTrackerWriteAddAndTransitionButRefusesDeleteAndEdit() {
    assertThat(
            TrackerWriteFence.refusedFor(AssistantCallKind.TRACKER_WRITE, ReadOnlyTools.MCP_WRITES))
        .doesNotContain("mcp__*__add*", "mcp__*__comment*", "mcp__*__transition*")
        .contains("mcp__*__delete*", "mcp__*__edit*");
  }
}
