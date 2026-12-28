package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.protocol.MergeRequestRead;
import dev.jagt.orchestrator.protocol.TicketRead;
import dev.jagt.orchestrator.protocol.read.ReviewRead;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

class HeadlessClaudeTest {

  private final FakeProcesses runner =
      new FakeProcesses()
          .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
  private final HeadlessClaude claude =
      headlessClaude().build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));

  @Nested
  class RefusedReads {

    @Test
    void readThatNamesWhatStoppedItComesBackUnreadableInsteadOfAsMissingRequest() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      """
                      {"structured_output":{"exists":false,"failure":"no GitLab MCP tool in this session",\
                      "sourceBranch":"","targetBranch":"","title":""}}\
                      """,
                      ""));

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
              .read(
                  "Read https://git.example.com/g/p/-/merge_requests/7.",
                  MergeRequestRead.SCHEMA.json(),
                  "https://git.example.com/g/p/-/merge_requests/7",
                  AssistantCallKind.MR_READ);

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure()).isEqualTo("no GitLab MCP tool in this session");
    }

    @Test
    void readRefusedByTheBreakerFailsAsUnavailableNotAsDidNotReturn() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      1,
                      """
                      {"duration_api_ms":0,"stop_reason":"stop_sequence",\
                      "session_id":"d638fd9d-2a7c-449d-8e68-a64542931b9c","total_cost_usd":0,\
                      "usage":{"output_tokens_details":{"thinking_tokens":0},"input_tokens":0,\
                      "cache_creation_input_tokens":0,"cache_read_input_tokens":0,"output_tokens":0,\
                      "server_tool_use":{"web_search_requests":0,"web_fetch_requests":0},"service_tier":"standard",\
                      "cache_creation":{"ephemeral_1h_input_tokens":0,"ephemeral_5m_input_tokens":0},"inference_geo":"",\
                      "iterations":[],"speed":"standard","fallback_credit":null},"modelUsage":{},"permission_denials":[],\
                      "terminal_reason":"api_error","fast_mode_state":"off",\
                      "fast_mode_disabled_reason":"sdk_opt_in_required","subagent_stats":{"spawned":0,\
                      "requested":{"background":0,"foreground":0,"unset":0},"started_in_background":0,"max_depth":0,\
                      "spawned_by_subagents":0,"completed":0,"failed":0,"killed":{"parent":0,"user":0,"system":0},\
                      "refused":{"depth_limit":0,"concurrency_limit":0,"budget":0},"by_type":{}},"safety_stops":0,\
                      "is_error":true,"num_turns":1,"subtype":"success","api_error_status":529,\
                      "result":"API Error: 529 Overloaded. This is a server-side issue,\
                       usually temporary — try again in a moment. If it persists,\
                       check your inference gateway (127.0.0.1:18529).","type":"result","duration_ms":733,\
                      "uuid":"02368b97-942b-4e63-9855-74344bfb179e","queued_turn_count":0,"result_index":0}\
                      """,
                      ""));
      var claude =
          headlessClaude()
              .withBreaker(AssistantProperties.empty().withBreakerFailures(1))
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));
      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      org.assertj.core.api.Assertions.assertThatThrownBy(() ->
              claude.read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ))
          .isInstanceOf(dev.jagt.orchestrator.port.assistant.AssistantUnavailable.class);
    }

    @Test
    void discardsAnAnswerWhoseRunNoCallOfReachedTheReadGate() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      ReadOnlyTools reads = mock(ReadOnlyTools.class);
      when(reads.lift(any())).thenReturn(Optional.of("no call reached the read gate"));

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), reads)
              .read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ);

      assertThat(answer.facts()).isEmpty();
    }

    @Test
    void namesTheReadGateAndItsErrorWhenItRefusedEveryCallOfTheRun() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      "{\"result\":\"done\",\"permission_denials\":[{\"tool_name\":"
                          + "\"StructuredOutput\",\"error\":\"curl: not found\"}]}",
                      ""));
      ReadOnlyTools reads = mock(ReadOnlyTools.class);
      when(reads.refusals(any())).thenReturn(1);
      when(reads.lift(any())).thenReturn(Optional.of("no call reached the read gate"));

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), reads)
              .read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ);

      assertThat(answer.failure()).contains("read gate", "curl: not found");
    }

    @Test
    void tellsTheRetryWhyTheFirstReplyWasRefused() {
      runner.answeringInTurn(
          new Processes.Result(0, "{\"result\":\"The request is open.\"}", ""),
          new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));

      claude.read(
          "Read https://host/mr/9.",
          ReviewRead.SCHEMA.json(),
          "https://host/mr/9",
          AssistantCallKind.REVIEW_SWEEP);

      assertThat(runner.issued()).hasSize(2);
      assertThat(runner.issued().get(1))
          .contains(
              "Read https://host/mr/9.\n\n"
                  + "Your last reply was prose without the StructuredOutput call: answer through"
                  + " StructuredOutput alone.");
    }

    @ParameterizedTest
    @CsvSource({"1,0,true", "0,2,true", "0,0,false"})
    void saysRetriedReadWasRefusedWhenEitherAttemptWasRefusedAtTheGate(
        int first, int second, boolean expected) {
      FakeProcesses runner =
          new FakeProcesses()
              .answeringInTurn(
                  new Processes.Result(0, "{\"result\":\"The request is open.\"}", ""),
                  new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      ReadOnlyTools reads = mock(ReadOnlyTools.class);
      when(reads.refusals(any())).thenReturn(first, second);

      var answer =
          headlessClaude()
              .build(runner, mock(UsageTracker.class), reads)
              .read(
                  "Read ABC-42.",
                  TicketRead.SCHEMA.json(),
                  "ABC-42",
                  AssistantCallKind.TICKET_READ);

      assertThat(answer.refused()).isEqualTo(expected);
    }
  }

  @Nested
  class ToolAccess {

    @Test
    void callsOnlyTheAllowedReadsAndRefusesWhateverElseWouldPrompt() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      ReadOnlyTools reads = mock(ReadOnlyTools.class);
      when(reads.allowed(AssistantCallKind.TICKET_READ)).thenReturn(List.of("mcp__acme__get*"));
      var claude = headlessClaude().build(runner, mock(UsageTracker.class), reads);

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command)
          .containsSequence("--permission-mode", "dontAsk")
          .endsWith("--allowedTools", "mcp__acme__get*")
          .doesNotContain("bypassPermissions");
    }

    @Test
    void loadsNoBuiltInToolSoTicketCannotAskTheReadForShell() {

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command).containsSequence("--tools", "");
    }

    @Test
    void refusesEveryMcpToolNamedAsWriteSoTicketCannotAskTheReadToChangeTheHost() {

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command)
          .contains(
              "mcp__*__create*",
              "mcp__*__save*",
              "mcp__*__accept*",
              "mcp__*__transition*",
              "mcp__*__evaluate*",
              "mcp__*__python*",
              "mcp__*__navigate*");
    }

    @Test
    void loadsOnlyTheDeclaredMcpServersInsteadOfWhateverTheHumanHasInstalled() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      var claude =
          headlessClaude()
              .withProperties(
                  AssistantProperties.empty()
                      .withMcpConfig(
                          "{\"mcpServers\":{\"a\":{\"command\":\"x\"},\"b\":{\"command\":\"y\"}}}"))
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command)
          .containsSequence(
              "--mcp-config",
              "{\"mcpServers\":{\"a\":{\"command\":\"x\"},\"b\":{\"command\":\"y\"}}}");
      assertThat(command).contains("--strict-mcp-config");
      assertThat(command).containsSequence("--setting-sources", "user,project,local");
    }

    @Test
    void inheritsTheHumansOwnMcpServersWhenTheInstallDeclaresNone() {

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command).containsSequence("--setting-sources", "user,project,local");
      assertThat(command).doesNotContain("--strict-mcp-config");
    }

    @Test
    void switchesOffTheDisabledPluginsWhenTheReadInheritsTheHumansServers() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      var claude =
          headlessClaude()
              .withClaude(
                  new ClaudeProperties(
                      "", "", "", List.of("acme-tracker@market", " ", "acme-host@market")))
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      assertThat(runner.command())
          .containsSequence(
              "--settings",
              "{\"enabledPlugins\":{\"acme-tracker@market\":false,\"acme-host@market\":false}}");
    }

    @Test
    void passesNoPluginSettingWhenNoPluginIsDisabled() {

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      assertThat(runner.command()).doesNotContain("--settings");
    }

    @Test
    void leavesPluginsToThePinnedServersWhenTheInstallDeclaresThem() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      var claude =
          headlessClaude()
              .withClaude(new ClaudeProperties("", "", "", List.of("acme-tracker@market")))
              .withProperties(AssistantProperties.empty().withMcpConfig("/etc/servers.json"))
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      assertThat(runner.command()).doesNotContain("--settings");
    }
  }

  @Nested
  class CallShape {

    @Test
    void runsTheConfiguredModelInsteadOfWhateverTheHumansDefaultCostsToday() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      var claude =
          headlessClaude()
              .withProperties(AssistantProperties.empty().withModel("haiku"))
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command).containsSequence("--model", "haiku");
    }

    @Test
    void inheritsTheHumansOwnModelWhenNoneIsConfigured() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      var claude =
          headlessClaude()
              .withProperties(AssistantProperties.empty().withModel(""))
              .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command).doesNotContain("--model");
    }

    @Test
    void asksForTheJsonEnvelopeSoEveryCallCarriesItsOwnCost() {

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command).containsSequence("--output-format", "json");
    }

    @Test
    void keepsTheWorktreeOutOfTheSystemPromptSoEveryReadSharesOneCache() {

      claude.read(
          "Read https://host/mr/9.",
          ReviewRead.SCHEMA.json(),
          "https://host/mr/9",
          AssistantCallKind.REVIEW_SWEEP);

      List<String> command = runner.command();
      assertThat(command).contains("--exclude-dynamic-system-prompt-sections");
    }

    @Test
    void leavesNoTranscriptBehindSinceNothingResumesOneShot() {

      claude.read(
          "Read https://host/mr/9.",
          ReviewRead.SCHEMA.json(),
          "https://host/mr/9",
          AssistantCallKind.REVIEW_SWEEP);

      List<String> command = runner.command();
      assertThat(command).contains("--no-session-persistence");
    }

    @Test
    void cachesForMinutesSinceNoLaterReadComesBackWithinTheHour() {

      claude.read(
          "Read https://host/mr/9.",
          ReviewRead.SCHEMA.json(),
          "https://host/mr/9",
          AssistantCallKind.REVIEW_SWEEP);

      List<String> command = runner.command();
      assertThat(command).startsWith("env", "FORCE_PROMPT_CACHING_5M=1");
    }

    @Test
    void waitsForTheMcpServersSoAnAccountConnectorStillConnectingIsNotReadAsNoTools() {

      claude.read(
          "Read https://host/mr/9.",
          ReviewRead.SCHEMA.json(),
          "https://host/mr/9",
          AssistantCallKind.REVIEW_SWEEP);

      List<String> command = runner.command();
      assertThat(command.subList(0, command.indexOf("claude")))
          .contains("MCP_CONNECTION_NONBLOCKING=false");
    }

    @Test
    void capsTheReviewSweepAtEightTurnsSoItCannotReReadTheRequestForever() {

      claude.read(
          "Read https://host/mr/9.",
          ReviewRead.SCHEMA.json(),
          "https://host/mr/9",
          AssistantCallKind.REVIEW_SWEEP);

      List<String> command = runner.command();
      assertThat(command).containsSequence("--max-turns", "8");
    }

    @Test
    void capsNoTurnsOfKindThatHasNoCap() {

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command).doesNotContain("--max-turns");
    }

    @Test
    void capsTheCliRetriesSoAnOutageEndsInsideTheTimeoutWithItsOwnError() {

      claude.read(
          "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command).contains("CLAUDE_CODE_MAX_RETRIES=2");
    }
  }

  @Nested
  class ReadFence {

    @ParameterizedTest
    @MethodSource("readCalls")
    void logsTheCallsOfReadByToolRatherThanPrintingWhatEachRead(
        List<String> calls, String expected) {
      ReadOnlyTools reads = mock(ReadOnlyTools.class);
      when(reads.calls(any())).thenReturn(calls);
      try (FakeLogCapture log = new FakeLogCapture(HeadlessClaude.class)) {
        headlessClaude()
            .build(runner, mock(UsageTracker.class), reads)
            .read(
                "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

        assertThat(log.events())
            .filteredOn(event -> "assistant read".equals(event.getMessage()))
            .flatExtracting(event ->
                event.getKeyValuePairs().stream().map(pair -> pair.key + "=" + pair.value).toList())
            .contains("ref=ABC-42", expected);
      }
    }

    private static Stream<Arguments> readCalls() {
      return Stream.of(
          Arguments.of(
              List.of(
                  "Bash {command=ls src}",
                  "Read {file_path=src/Foo.java}",
                  "Bash {command=git diff --stat}"),
              "calls={Bash=2, Read=1}"),
          Arguments.of(
              List.of(
                  "mcp__acme__get_issue {issueIdOrKey=ABC-42}",
                  "StructuredOutput {text=# ABC-42 the whole ticket}"),
              "calls={mcp__acme__get_issue=1}"));
    }

    @Test
    void logsTheSizeOfTheToolResultsTheFenceReceivedWithTheCallsTokens() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      "{\"structured_output\":{\"exists\":false},\"usage\":{\"input_tokens\":3}}",
                      ""));
      ReadOnlyTools reads = mock(ReadOnlyTools.class);
      when(reads.resultChars(any())).thenReturn(4321);
      try (FakeLogCapture log = new FakeLogCapture(HeadlessReplies.class)) {
        headlessClaude()
            .build(runner, mock(UsageTracker.class), reads)
            .read(
                "Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

        assertThat(log.events())
            .filteredOn(event -> "assistant call tokens".equals(event.getMessage()))
            .singleElement()
            .satisfies(event ->
                assertThat(event.getKeyValuePairs())
                    .extracting(pair -> pair.key + "=" + pair.value)
                    .contains("resultChars=4321"));
      }
    }

    @Test
    void holdsReadToItsOwnReadsAndItsAnswerUntilItReturns() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
      ReadOnlyTools reads = mock(ReadOnlyTools.class);
      when(reads.allowed(AssistantCallKind.TICKET_READ)).thenReturn(List.of("mcp__acme__get*"));
      when(reads.fence(any(), any(), any())).thenReturn(List.of("--settings", "{\"hooks\":{}}"));

      headlessClaude()
          .build(runner, mock(UsageTracker.class), reads)
          .read("Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      ArgumentCaptor<String> fence = ArgumentCaptor.captor();
      verify(reads)
          .fence(
              fence.capture(),
              eq(new ReadScope(List.of(), List.of("mcp__acme__get*", "StructuredOutput"), false)),
              any());
      verify(reads).lift(fence.getValue());
      List<String> command = runner.command();
      assertThat(command).containsSequence("--settings", "{\"hooks\":{}}");
    }

    @Test
    void holdsEveryCallToTheConfiguredSpendCeiling() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));

      headlessClaude()
          .withProperties(AssistantProperties.empty().withMaxCostUsd(1.5))
          .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class))
          .read("Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", AssistantCallKind.TICKET_READ);

      List<String> command = runner.command();
      assertThat(command).containsSequence("--max-budget-usd", "1.50");
    }
  }
}
