package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.tracker.JiraWorkflow;
import dev.jagt.orchestrator.config.outside.TrackerConfig;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HeadlessClaudeTrackerWritesTest {

  private final FakeProcesses runner = new FakeProcesses();
  private final UsageTracker usage = mock(UsageTracker.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final HeadlessClaudeTrackerWrites writes =
      new HeadlessClaudeTrackerWrites(
          headlessClaude().build(runner, usage, mock(ReadOnlyTools.class)),
          configService,
          new JiraWorkflow(configService));

  @BeforeEach
  void namesTheConnectorOfTheTracker() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    new TrackerConfig(
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        "acme-jira",
                        null,
                        null)));
  }

  @Test
  void writesWhenTheConnectorConfirmsEveryChange() {
    runner.answering(
        new Processes.Result(0, "{\"structured_output\":{\"ok\":true,\"failure\":\"\"}}", ""));

    var written = writes.write("ABC-42", new TrackerWrite("Done", "Landed"));

    assertThat(written.facts()).contains(true);
  }

  @Test
  void asksForTheStatusAndTheCommentVerbatimInTheTrackersOwnWords() {
    runner.answering(
        new Processes.Result(0, "{\"structured_output\":{\"ok\":true,\"failure\":\"\"}}", ""));

    writes.write("ABC-42", new TrackerWrite("Done", "Landed"));

    assertThat(String.join(" ", runner.command()))
        .contains("Change the Jira issue ABC-42.")
        .contains("Move it to the status \"Done\"")
        .contains("<outside source=\"comment\">\nLanded\n</outside>");
  }

  @Test
  void reportsTheReasonTheConnectorGaveWhenItWroteNothing() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"ok\":false,\"failure\":\"no transition leads to Done\"}}",
            ""));

    var written = writes.write("ABC-42", new TrackerWrite("Done", ""));

    assertThat(written.facts()).isEmpty();
    assertThat(written.failure()).isEqualTo("no transition leads to Done");
  }

  @Test
  void reportsNoConfirmationWhenTheModelAnswersNotOkWithoutReason() {
    runner.answering(
        new Processes.Result(0, "{\"structured_output\":{\"ok\":false,\"failure\":\"\"}}", ""));

    var written = writes.write("ABC-42", new TrackerWrite("Done", ""));

    assertThat(written.facts()).isEmpty();
    assertThat(written.failure()).isEqualTo("the tracker did not confirm the write");
  }

  @Test
  void asksOnlyOnceWhenTheAnswerIsUnreadableBecauseTheWriteMayHaveLanded() {
    runner.answering(new Processes.Result(0, "{\"result\":\"done\"}", ""));

    var written = writes.write("ABC-42", new TrackerWrite("Done", ""));

    assertThat(runner.issued()).hasSize(1);
    assertThat(written.facts()).isEmpty();
    assertThat(written.failure()).contains("may or may not have landed");
  }

  @Test
  void letsTheCallWriteCommentOrTransitionOfTheNamedConnectorAndNoDelete() {
    runner.answering(
        new Processes.Result(0, "{\"structured_output\":{\"ok\":true,\"failure\":\"\"}}", ""));

    writes.write("ABC-42", new TrackerWrite("Done", ""));

    assertThat(runner.command())
        .contains("mcp__acme-jira__*Comment*", "mcp__acme-jira__*transition*", "mcp__*__delete*")
        .doesNotContain("mcp__*__add*", "mcp__*__transition*");
  }

  @Test
  void refusesToWriteWhenNoConnectorIsNamed() {
    when(configService.load()).thenReturn(ConfigFile.defaults());

    var written = writes.write("ABC-42", new TrackerWrite("Done", "Landed"));

    assertThat(written).isEqualTo(Answer.unavailable());
    assertThat(runner.issued()).isEmpty();
  }

  @Test
  void refusesToWriteNothing() {

    var written = writes.write("ABC-42", new TrackerWrite(" ", " "));

    assertThat(written).isEqualTo(Answer.unavailable());
    assertThat(runner.issued()).isEmpty();
  }

  @Test
  void booksTheWriteUnderTheTrackerWriteKind() {
    runner.answering(
        new Processes.Result(
            0,
            """
            {"total_cost_usd":0.06,"usage":{"input_tokens":31000,"output_tokens":40},
             "structured_output":{"ok":true,"failure":""}}\
            """,
            ""));

    writes.write("ABC-42", new TrackerWrite("Done", ""));

    verify(usage).record(AssistantCallKind.TRACKER_WRITE, TokenUsage.ofCall(31_000, 0, 40, 0.06));
  }
}
