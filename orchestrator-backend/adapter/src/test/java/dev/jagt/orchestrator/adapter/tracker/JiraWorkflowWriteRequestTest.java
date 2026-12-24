package dev.jagt.orchestrator.adapter.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import org.junit.jupiter.api.Test;

class JiraWorkflowWriteRequestTest {

  private final JiraWorkflow workflow = new JiraWorkflow(mock(ConfigService.class));

  @Test
  void asksToFindTheTransitionLeadingToTheStatusAndToAddTheCommentVerbatim() {

    String request = workflow.writeRequest("ABC-42", new TrackerWrite("Done", "Landed {link}"));

    assertThat(request)
        .startsWith("Change the Jira issue ABC-42.")
        .contains("read the transitions Jira offers", "whose target status is that status")
        .contains("<outside source=\"comment\">\nLanded {link}\n</outside>");
  }

  @Test
  void asksForNoTransitionWhereNoneIsWritten() {

    String request = workflow.writeRequest("ABC-42", new TrackerWrite("", "Landed"));

    assertThat(request).doesNotContain("transitions").contains("Landed");
  }

  @Test
  void asksForNoCommentWhereNoneIsWritten() {

    String request = workflow.writeRequest("ABC-42", new TrackerWrite("Done", ""));

    assertThat(request).doesNotContain("comment");
  }
}
