package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class HeadlessClaudeRoundReviewerTest {

  @TempDir private Path worktree;

  @ParameterizedTest
  @CsvSource({"CHECKER,false", "DECIDER,true"})
  void grantsNoWriteToolAndOffersPressOnlyToDecidersWhenRoundIsRead(
      RoundReviewer.Round.Reader reader, boolean offersPress) {
    FakeProcesses runner =
        new FakeProcesses().answering(new Processes.Result(0, "{\"structured_output\":{}}", ""));
    HeadlessClaudeRoundReviewer reviewer =
        new HeadlessClaudeRoundReviewer(
            headlessClaude().build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class)),
            ClaudeProperties.defaults(),
            AssistantProperties.empty());

    reviewer.review(
        new RoundReviewer.Round(
            "", "Read the round.", List.of(worktree), "", reader, AssistantCallKind.MASTER_REVIEW));

    List<String> argv = runner.command();
    assertThat(argv.get(argv.indexOf("--json-schema") + 1).contains("\"press\""))
        .isEqualTo(offersPress);
    assertThat(argv.get(argv.indexOf("--tools") + 1)).isEqualTo("Read,Grep,Glob,Bash");
    assertThat(argv.subList(argv.indexOf("--allowedTools"), argv.size()))
        .contains(
            "Bash(git diff:*)",
            "Bash(git log:*)",
            "Bash(grep:*)",
            "Bash(rg:*)",
            "Bash(cat:*)",
            "Bash(head:*)",
            "Bash(tail:*)",
            "Bash(ls:*)",
            "Bash(wc:*)",
            "Bash(find:*)",
            "Bash(git ls-tree:*)",
            "Bash(git cat-file:*)",
            "Bash(git -C * log*)",
            "Bash(git -C * diff*)")
        .doesNotContain("Bash(git -C:*)")
        .noneMatch(tool -> tool.startsWith("Write") || tool.startsWith("Edit"))
        .noneMatch(tool -> tool.startsWith("Bash(git push") || tool.startsWith("Bash(curl"));
    assertThat(argv.subList(argv.indexOf("--disallowedTools"), argv.indexOf("--allowedTools")))
        .contains(
            "Write",
            "Edit",
            "Bash(git push:*)",
            "Bash(git commit:*)",
            "Bash(git -C * push*)",
            "Bash(git -C * commit*)",
            "Bash(git -C * reset*)",
            "Bash(git -C * merge*)",
            "Bash(git -C * add*)",
            "Bash(git -C * branch*)",
            "Bash(git -C * tag*)",
            "Bash(git -C * rebase*)",
            "Bash(git -C * -c *)",
            "Bash(*>*)",
            "Bash(find * -exec*)",
            "Bash(find * -delete*)",
            "Bash(find * -fprint*)",
            "Bash(find * -ok*)",
            "Bash(rg * --pre*)",
            "Bash(*review_replies.md*)",
            "Read(**/review_replies.md)");
  }

  @ParameterizedTest
  @EnumSource(
      value = AssistantCallKind.class,
      names = {"MASTER_REVIEW", "MASTER_PLAN", "MASTER_ANSWER", "MASTER_STOP", "STOP_TRIAGE"})
  void meteresTheCallUnderTheKindOfTheRound(AssistantCallKind kind) {
    UsageTracker usage = mock(UsageTracker.class);
    FakeProcesses runner =
        new FakeProcesses()
            .answering(
                new Processes.Result(
                    0,
                    "{\"structured_output\":{},\"total_cost_usd\":0.01,"
                        + "\"usage\":{\"input_tokens\":10,"
                        + "\"output_tokens\":5}}",
                    ""));
    HeadlessClaudeRoundReviewer reviewer =
        new HeadlessClaudeRoundReviewer(
            headlessClaude().build(runner, usage, mock(ReadOnlyTools.class)),
            ClaudeProperties.defaults(),
            AssistantProperties.empty());

    reviewer.review(
        new RoundReviewer.Round(
            "",
            "Read the round.",
            List.of(worktree),
            "",
            RoundReviewer.Round.Reader.CHECKER,
            kind));

    verify(usage).record(eq(kind), any());
  }

  @Test
  void tellsTheMasterReviewToAnswerNowAfterTwelveCalls() {
    ReadOnlyTools reads = mock(ReadOnlyTools.class);
    FakeProcesses runner =
        new FakeProcesses().answering(new Processes.Result(0, "{\"structured_output\":{}}", ""));
    HeadlessClaudeRoundReviewer reviewer =
        new HeadlessClaudeRoundReviewer(
            headlessClaude().build(runner, mock(UsageTracker.class), reads),
            ClaudeProperties.defaults(),
            AssistantProperties.empty());

    reviewer.review(
        new RoundReviewer.Round(
            "",
            "Read the round.",
            List.of(worktree),
            "",
            RoundReviewer.Round.Reader.CHECKER,
            AssistantCallKind.MASTER_REVIEW));

    verify(reads).fence(any(), any(), eq(OptionalInt.of(12)));
  }
}
