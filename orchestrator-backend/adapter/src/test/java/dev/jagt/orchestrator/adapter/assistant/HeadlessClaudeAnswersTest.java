package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.protocol.MergeRequestRead;
import dev.jagt.orchestrator.protocol.ProjectRead;
import dev.jagt.orchestrator.protocol.TicketRead;
import dev.jagt.orchestrator.protocol.read.ReviewRead;
import dev.jagt.orchestrator.protocol.read.TicketSearch;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HeadlessClaudeAnswersTest {

  private final FakeProcesses runner =
      new FakeProcesses()
          .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
  private final HeadlessClaude claude =
      headlessClaude().build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));

  @Test
  void readsNoFactsFromAnAnswerCarryingOnlyTheSchemasGenericFields() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"type\":\"result\",\"is_error\":false,\"result\":\"{\\\"title\\\":\\\"Late"
                + " invoice mail\\\",\\\"url\\\":\\\"\\\"}\"}",
            ""));

    var answer =
        claude.read(
            "Read ABC-7.", TicketRead.SCHEMA.json(), "ABC-7", AssistantCallKind.TICKET_READ);

    assertThat(answer.facts()).isEmpty();
  }

  @Test
  void fallsBackToTheResultStringWhenTheEnvelopeCarriesNoParsedOutput() {
    runner.answering(
        new Processes.Result(
            0,
            """
            {"type":"result","is_error":false,
             "result":"{\\"exists\\":true,\\"key\\":\\"ABC-7\\",\\"title\\":\\"Late invoice mail\\",\
            \\"trackerProject\\":\\"ABC\\",\\"labels\\":[],\\"url\\":\\"\\"}"}\
            """,
            ""));

    var facts =
        claude
            .read("Read ABC-7.", TicketRead.SCHEMA.json(), "ABC-7", AssistantCallKind.TICKET_READ)
            .facts();

    assertThat(facts).map(answer -> answer.path("title").asString()).contains("Late invoice mail");
  }

  @Test
  void readsTheSchemasObjectModelFencedInsideItsProse() {
    FakeProcesses runner =
        new FakeProcesses()
            .answering(
                new Processes.Result(
                    0,
                    """
                    {"type":"result","is_error":false,
                     "result":"The search returned no matching issues.\\n\\n```json\\n{\\"failure\\": \\"\\", \\"keys\\": []}\\n```"}\
                    """,
                    ""));

    var facts =
        headlessClaude()
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
            .read(
                "Find assignee = me.",
                TicketSearch.SCHEMA.json(),
                "assignee = me",
                AssistantCallKind.INTAKE)
            .facts();

    assertThat(facts).map(answer -> answer.path("keys").isEmpty()).contains(true);
  }

  @Test
  void namesTheModelsOwnWordsWhenItAnsweredPastTheSchema() {
    try (FakeLogCapture log = new FakeLogCapture(SchemaAnswer.class)) {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      """
                      {"type":"result","is_error":false,
                       "result":"I need the GitLab MCP server logged in before I can read this request."}\
                      """,
                      ""));

      headlessClaude()
          .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
          .read(
              "Read https://host/mr/9.",
              ReviewRead.SCHEMA.json(),
              "https://host/mr/9",
              AssistantCallKind.REVIEW_SWEEP);

      assertThat(log.events())
          .filteredOn(event -> "assistant answered outside the schema".equals(event.getMessage()))
          .flatExtracting(ILoggingEvent::getKeyValuePairs)
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("said=I need the GitLab MCP server logged in before I can read this request.");
    }
  }

  @Test
  void asksOnceMoreWhenTheModelClaimedTheSchemaToolButTheEnvelopeCarriesNoObject() {
    FakeProcesses runner =
        new FakeProcesses()
            .answeringInTurn(
                new Processes.Result(
                    0,
                    """
                    {"type":"result","is_error":false,
                     "result":"I have already called the StructuredOutput tool with project abc."}\
                    """,
                    ""),
                new Processes.Result(
                    0,
                    """
                    {"structured_output":{"failure":"","project":"abc","reason":"named","rule":""}}\
                    """,
                    ""));

    var answer =
        headlessClaude()
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
            .read(
                "Place ABC-42.",
                ProjectRead.schemaFor(Set.of("abc", "xyz")).json(),
                "ABC-42",
                AssistantCallKind.ROUTE);

    assertThat(answer.facts()).map(facts -> facts.path("project").asString()).contains("abc");
  }

  @Test
  void readsNoFactsFromAnAnswerNamingNoneOfTheSchemasFields() {
    FakeProcesses runner =
        new FakeProcesses()
            .answering(
                new Processes.Result(
                    0,
                    """
                    {"type":"result","is_error":false,
                     "result":"{\\"error\\":\\"the GitLab MCP server is not authenticated\\"}"}\
                    """,
                    ""));

    var answer =
        headlessClaude()
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
            .read(
                "Read https://host/mr/9.",
                MergeRequestRead.SCHEMA.json(),
                "https://host/mr/9",
                AssistantCallKind.MR_READ);

    assertThat(answer.facts()).isEmpty();
  }

  @Test
  void readsNoFactsFromAnAnswerThatIsJsonButNotTheSchemasObject() {
    FakeProcesses runner =
        new FakeProcesses()
            .answering(
                new Processes.Result(
                    0,
                    """
                    {"type":"result","is_error":false,"result":"\\"no such merge request\\""}\
                    """,
                    ""));

    var answer =
        headlessClaude()
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
            .read(
                "Read https://host/mr/9.",
                MergeRequestRead.SCHEMA.json(),
                "https://host/mr/9",
                AssistantCallKind.MR_READ);

    assertThat(answer.facts()).isEmpty();
  }
}
