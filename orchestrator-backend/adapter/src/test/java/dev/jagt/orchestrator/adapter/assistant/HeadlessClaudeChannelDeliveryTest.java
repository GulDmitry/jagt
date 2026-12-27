package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.ChannelReport;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.ChannelReport.Outcome;
import dev.jagt.orchestrator.port.channel.ModelSettings;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HeadlessClaudeChannelDeliveryTest {

  private static final ModelSettings PLAIN =
      new ModelSettings(Path.of("chat.md"), List.of("browser"), Duration.ofMinutes(5), null, null);

  private final FakeProcesses runner = new FakeProcesses();
  private final UsageTracker usage = mock(UsageTracker.class);
  private final HeadlessClaudeRoutingAssistant assistant =
      new HeadlessClaudeRoutingAssistant(
          headlessClaude().build(runner, usage, mock(ReadOnlyTools.class)));

  @Test
  void readsTheOutcomeTheRetryTheReasonAndTheEvidenceOfTheAnswer() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"outcome\":\"failed\",\"retry\":true,"
                + "\"reason\":\"chat not loaded\",\"evidence\":\"\"}}",
            ""));

    var answer = assistant.deliver("chat", "Post it.", "{}", PLAIN);

    assertThat(answer.facts())
        .contains(new ChannelReport(Outcome.FAILED, true, "chat not loaded", ""));
  }

  @ParameterizedTest
  @CsvSource({"delivered,DELIVERED", "skipped,SKIPPED", "failed,FAILED"})
  void readsAnOutcomeOfTheThreeAsItself(String said, Outcome outcome) {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"outcome\":\""
                + said
                + "\",\"retry\":false,"
                + "\"reason\":\"\",\"evidence\":\"\"}}",
            ""));

    var answer = assistant.deliver("chat", "Post it.", "{}", PLAIN);

    assertThat(answer.facts().orElseThrow().outcome()).isEqualTo(outcome);
  }

  @Test
  void readsAnOutcomeOutsideTheThreeAsFailed() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"outcome\":\"maybe\",\"retry\":true,"
                + "\"reason\":\"\",\"evidence\":\"\"}}",
            ""));

    var answer = assistant.deliver("chat", "Post it.", "{}", PLAIN);

    assertThat(answer.facts().orElseThrow().outcome()).isEqualTo(Outcome.FAILED);
  }

  @Test
  @Tag("scenario:notification-routing/a-listed-server-acts")
  void allowsEveryToolOfTheListedServerAndRefusesNoWriteByName() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"outcome\":\"skipped\",\"retry\":false,"
                + "\"reason\":\"\",\"evidence\":\"\"}}",
            ""));

    assistant.deliver("chat", "Post it.", "{}", PLAIN);

    assertThat(runner.command())
        .contains("mcp__browser__*")
        .doesNotContain("--disallowedTools", "mcp__*__click*");
  }

  @Test
  void asksTheModelAndTheEffortTheChannelNames() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"outcome\":\"skipped\",\"retry\":false,"
                + "\"reason\":\"\",\"evidence\":\"\"}}",
            ""));
    ModelSettings named =
        new ModelSettings(Path.of("chat.md"), List.of(), Duration.ofMinutes(5), "sonnet", "high");

    assistant.deliver("chat", "Post it.", "{}", named);

    assertThat(runner.command()).containsSubsequence("--model", "sonnet", "--effort", "high");
  }

  @Test
  void asksThePromptAsTheTaskAndTheInputAsData() {
    runner.answering(
        new Processes.Result(
            0,
            "{\"structured_output\":{\"outcome\":\"skipped\",\"retry\":false,"
                + "\"reason\":\"\",\"evidence\":\"\"}}",
            ""));

    assistant.deliver("chat", "Post it.", "{\"point\":\"deployed\"}", PLAIN);

    assertThat(String.join(" ", runner.command()))
        .contains("<task>Post it.</task>")
        .contains("<input>{\"point\":\"deployed\"}</input>");
  }

  @Test
  @Tag("scenario:notification-routing/the-answer-cannot-be-trusted")
  void asksOnlyOnceWhenTheAnswerIsUnreadableBecauseThePostMayHaveLanded() {
    runner.answering(new Processes.Result(0, "{\"result\":\"posted it\"}", ""));

    var answer = assistant.deliver("chat", "Post it.", "{}", PLAIN);

    assertThat(answer.facts()).isEmpty();
    assertThat(runner.issued()).hasSize(1);
  }

  @Test
  @Tag("scenario:unpriced-cost/a-model-channel-delivers")
  void booksTheCallUnderTheChannelDeliveryKind() {
    runner.answering(
        new Processes.Result(
            0,
            """
            {"total_cost_usd":0.06,"usage":{"input_tokens":31000,"output_tokens":40},
             "structured_output":{"outcome":"skipped","retry":false,"reason":"","evidence":""}}\
            """,
            ""));

    assistant.deliver("chat", "Post it.", "{}", PLAIN);

    verify(usage)
        .record(AssistantCallKind.CHANNEL_DELIVERY, TokenUsage.ofCall(31_000, 0, 40, 0.06));
  }
}
