package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class HeadlessClaudeCodeHostAssistantTest {

  private final FakeProcesses runner =
      new FakeProcesses()
          .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
  private final HeadlessClaudeCodeHostAssistant assistant =
      new HeadlessClaudeCodeHostAssistant(
          headlessClaude().build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class)));

  @Nested
  class PipelineRead {
    @Test
    void constrainsThePipelineToFiveWordsSoMergeableRequestCannotComeBackFailed() {

      assistant.readReview("https://host/mr/9");

      List<String> command = runner.command();
      assertThat(command)
          .anyMatch(argument ->
              argument.contains(
                  "\"pipelineStatus\":{\"type\":\"string\",\"enum\":"
                      + "[\"success\",\"failed\",\"running\",\"none\",\"unknown\"]}"));
    }

    @Test
    void asksForTheHostsPipelineListSoFailedRunCannotComeBackAsNoPipeline() {

      assistant.readReview("https://host/mr/9");

      List<String> command = runner.command();
      assertThat(command)
          .anyMatch(argument ->
              argument.contains("LIST this request's pipelines")
                  && argument.contains("none ONLY when that listing came back EMPTY"));
    }

    @Test
    void asksForOneRequestReadAndOneNamedPipelineReadSoNoResultIsReadTwice() {

      assistant.readReview("https://host/mr/9");

      List<String> command = runner.command();
      assertThat(command)
          .anyMatch(argument ->
              argument.contains("ONE read of the request WITHOUT its discussion notes")
                  && argument.contains("ONE read of its pipelines")
                  && argument.contains("Never read again a result you already hold"));
    }

    @Test
    void readsTheJobThatFailedInsideTriggeredPipelineRatherThanTheTriggerItself() {

      assistant.readReview("https://host/mr/9");

      List<String> command = runner.command();
      assertThat(command)
          .anyMatch(argument ->
              argument.contains("A bridge or trigger job is never that job")
                  && argument.contains("read its verdict with that tool's own MCP"));
    }

    @Test
    void keepsRedRunReadableWhenTheFailingJobsLogIsNot() {

      assistant.readReview("https://host/mr/9");

      List<String> command = runner.command();
      assertThat(command)
          .anyMatch(argument ->
              argument.contains("A log or verdict you could not read" + " fails nothing")
                  && argument.contains("behind a discovery or category tool")
                  && argument.contains("never a word of your own about what you could not"));
    }
  }

  @Nested
  class FailureLogRelay {
    @Test
    void cutsFailureLogTooLongToRelayIntoWorktreeFile() {
      runner.answering(
          new Processes.Result(
              0,
              """
              {"type":"result","is_error":false,
               "structured_output":{"exists":true,"approved":false,"pipelineStatus":"failed",\
              "pipelineFailure":"LOG","openedAt":"","threads":[]}}\
              """
                  .replace("LOG", "x".repeat(5000)),
              ""));

      var facts = assistant.readReview("https://host/mr/9").facts();

      assertThat(facts).isPresent();
      assertThat(facts.get().pipeline().failure()).hasSize(2001).endsWith("…");
    }

    @Test
    void relaysFailureLogOfExactlyTheLimitWhole() {
      runner.answering(
          new Processes.Result(
              0,
              """
              {"type":"result","is_error":false,
               "structured_output":{"exists":true,"approved":false,"pipelineStatus":"failed",\
              "pipelineFailure":"LOG","openedAt":"","threads":[]}}\
              """
                  .replace("LOG", "x".repeat(2000)),
              ""));

      var facts = assistant.readReview("https://host/mr/9").facts();

      assertThat(facts).isPresent();
      assertThat(facts.get().pipeline().failure()).isEqualTo("x".repeat(2000));
    }
  }

  @Nested
  class ThreadRelay {
    @Test
    void asksTheModelForNoThreadSoItReadsNoDiscussionOfLargeRequest() {

      assistant.readReview("https://host/mr/9");

      assertThat(runner.command())
          .anyMatch(argument ->
              argument.contains("Never read the threads or notes")
                  && !argument.contains("threadsTotal")
                  && !argument.contains("signedInAs")
                  && !argument.contains("\"threads\""));
    }

    @Test
    void carriesNoThreadOfItsOwnWhateverTheModelAnswered() {
      runner.answering(
          new Processes.Result(
              0,
              """
              {"structured_output":{"exists":true,"approved":false,"pipelineStatus":"success","openedAt":"",\
              "threadsTotal":173,"threads":["https://host/mr/9#note_1\\nmia: Why?"]}}\
              """,
              ""));

      var facts = assistant.readReview("https://host/mr/9").facts();

      assertThat(facts.orElseThrow().discussion().threads()).isEmpty();
      assertThat(facts.orElseThrow().discussion().omitted()).isZero();
    }
  }

  @Nested
  class RequestRead {
    @Test
    void readsTheHostsWordThatTheRequestWasClosedUnmerged() {
      runner.answering(
          new Processes.Result(
              0,
              "{\"structured_output\":{\"exists\":true,\"approved\":false,\"pipelineStatus\":\""
                  + "none\","
                  + "\"closed\":true,\"merged\":false,\"openedAt\":\"\",\"threads\":[]}}",
              ""));

      var facts = assistant.readReview("https://host/mr/9").facts();

      assertThat(facts).isPresent();
      assertThat(facts.get().request().closed()).isTrue();
    }

    @Test
    void datesTheRequestFromTheHostsOwnTimestampRatherThanLeavingItBrandNew() {
      runner.answering(
          new Processes.Result(
              0,
              """
              {"type":"result","is_error":false,
               "structured_output":{"exists":true,"approved":false,"pipelineStatus":"success",\
              "openedAt":"2026-08-01T09:15:00Z","threads":[]}}\
              """,
              ""));

      var facts = assistant.readReview("https://host/mr/9").facts();

      assertThat(facts).isPresent();
      assertThat(facts.get().request().openedAt()).isEqualTo(1_785_575_700_000L);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"ABC-42", "ftp://host/mr/9"})
    void readsNoMergeRequestFromAnythingButWebAddress(String mrUrl) {

      assertThat(assistant.readMergeRequest(mrUrl).facts()).isEmpty();
      assertThat(runner.issued()).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"ABC-42", "ftp://host/mr/9"})
    void sweepsNoReviewFromAnythingButWebAddress(String mrUrl) {

      assertThat(assistant.readReview(mrUrl).facts()).isEmpty();
      assertThat(runner.issued()).isEmpty();
    }

    @Test
    void readsTheBranchesAndTheTitleOfMergeRequest() {
      runner.answering(
          new Processes.Result(
              0,
              "{\"structured_output\":{\"exists\":true,\"sourceBranch\":\"ABC-42-fix\","
                  + "\"targetBranch\":\"main\",\"title\":\"Fix the widget\"}}",
              ""));

      var facts = assistant.readMergeRequest("https://host/mr/9").facts();

      assertThat(facts).isPresent();
      assertThat(facts.get().exists()).isTrue();
      assertThat(facts.get().sourceBranch()).isEqualTo("ABC-42-fix");
      assertThat(facts.get().targetBranch()).isEqualTo("main");
      assertThat(facts.get().title()).isEqualTo("Fix the widget");
    }
  }
}
