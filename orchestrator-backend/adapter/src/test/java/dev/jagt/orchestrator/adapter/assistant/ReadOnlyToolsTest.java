package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.agent.TestHookEndpointBuilder.hookEndpoint;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.agent.HookEndpoint;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.service.gate.ReadGate;
import dev.jagt.orchestrator.service.gate.ReadScopes;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class ReadOnlyToolsTest {

  private final List<String> allowed =
      new ReadOnlyTools(
              mock(McpHealth.class),
              AssistantProperties.empty()
                  .withMcpConfig("{\"mcpServers\":{\"gitlab\":{\"command\":\"x\"}}}"),
              new ReadScopes(),
              mock(HookEndpoint.class))
          .allowed(AssistantCallKind.MR_READ);

  @Test
  void liftingTheFenceDiscardsTheResultSizesItsRunReported(@TempDir Path folder)
      throws IOException {
    HookEndpoint hooks = mock(HookEndpoint.class);
    Path sizes = folder.resolve("f1.sizes");
    Files.writeString(sizes, "42\n");
    when(hooks.resultFile("f1")).thenReturn(sizes);
    ReadOnlyTools tools =
        new ReadOnlyTools(
            mock(McpHealth.class), AssistantProperties.empty(), new ReadScopes(), hooks);

    tools.lift("f1");

    assertThat(sizes).doesNotExist();
  }

  @Nested
  class ReadAllowance {
    @Test
    void allowsOnlyTheReadShapedToolsOfEveryServerTheHumanLists() {
      McpHealth mcp = mock(McpHealth.class);
      when(mcp.servers()).thenReturn(new Reading.Read<>(List.of("plugin:acme:tracker")));

      List<String> allowed =
          new ReadOnlyTools(
                  mcp, AssistantProperties.empty(), new ReadScopes(), mock(HookEndpoint.class))
              .allowed(AssistantCallKind.MR_READ);

      assertThat(allowed)
          .contains("mcp__plugin_acme_tracker__get*", "mcp__plugin_acme_tracker__search*")
          .doesNotContain(
              "mcp__plugin_acme_tracker",
              "mcp__plugin_acme_tracker__*",
              "mcp__plugin_acme_tracker__query*");
    }

    @Test
    void allowsNoServerReadWhenTheCliCouldNotListItsServers() {
      McpHealth mcp = mock(McpHealth.class);
      when(mcp.servers()).thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));
      var named =
          AssistantProperties.empty().withAllowedTools(List.of("mcp__acme_jira__get_issue"));

      List<String> allowed =
          new ReadOnlyTools(mcp, named, new ReadScopes(), mock(HookEndpoint.class))
              .allowed(AssistantCallKind.MR_READ);

      assertThat(allowed).containsExactly("mcp__acme_jira__get_issue");
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__gitlab__mr_discussions",
          "mcp__gitlab__get_merge_request_notes",
          "mcp__gitlab__issue_notes"
        })
    void allowsReadNamedByTheDiscussionsOrNotesItReturns(String tool) {

      assertThat(allowed)
          .anyMatch(glob ->
              Pattern.compile(Pattern.quote(glob).replace("*", "\\E.*\\Q"))
                  .matcher(tool)
                  .matches());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__gitlab__whoami",
          "mcp__gitlab__discover_tools",
          "mcp__gitlab__get_job_trace",
          "mcp__gitlab__list_pipeline_jobs"
        })
    void allowsReadThatAsksWhoIsSignedInOrWhichToolsTheHostHas(String tool) {

      assertThat(allowed)
          .anyMatch(glob ->
              Pattern.compile(Pattern.quote(glob).replace("*", "\\E.*\\Q"))
                  .matcher(tool)
                  .matches());
    }

    @Test
    void allowsTheReadsOfTheDeclaredServersWhenTheServersArePinned() {

      assertThat(allowed).contains("mcp__gitlab__list*");
    }

    @Test
    void widensTheReadsWithTheHumansOwnListWhenOneIsNamed() {
      McpHealth mcp = mock(McpHealth.class);
      when(mcp.servers()).thenReturn(new Reading.Read<>(List.of("gitlab")));
      var named =
          AssistantProperties.empty().withAllowedTools(List.of("mcp__acme_jira__add_comment"));

      List<String> allowed =
          new ReadOnlyTools(mcp, named, new ReadScopes(), mock(HookEndpoint.class))
              .allowed(AssistantCallKind.TICKET_READ);

      assertThat(allowed).contains("mcp__acme_jira__add_comment", "mcp__gitlab__get*");
    }

    @ParameterizedTest
    @EnumSource(
        value = AssistantCallKind.class,
        names = {"CUSTOM_JOB", "CHANNEL_DELIVERY"})
    @Tag("scenario:notification-routing/a-listed-server-acts")
    void allowsNoServerReadToKindsThatNameTheirOwnWhateverTheHumanAllowedElsewhere(
        AssistantCallKind kind) {
      McpHealth mcp = mock(McpHealth.class);
      when(mcp.servers()).thenReturn(new Reading.Read<>(List.of("gitlab")));
      var named = AssistantProperties.empty().withAllowedTools(List.of("mcp__acme_jira"));

      List<String> allowed =
          new ReadOnlyTools(mcp, named, new ReadScopes(), mock(HookEndpoint.class)).allowed(kind);

      assertThat(allowed).isEmpty();
    }

    @Test
    void grantsBareServerTheHumanNamesOnlyItsReads() {
      McpHealth mcp = mock(McpHealth.class);
      when(mcp.servers()).thenReturn(new Reading.Read<>(List.of()));
      var named = AssistantProperties.empty().withAllowedTools(List.of("mcp__your-jira-mcp"));

      List<String> allowed =
          new ReadOnlyTools(mcp, named, new ReadScopes(), mock(HookEndpoint.class))
              .allowed(AssistantCallKind.TICKET_READ);

      assertThat(allowed)
          .contains("mcp__your-jira-mcp__get*", "mcp__your-jira-mcp__search*")
          .doesNotContain("mcp__your-jira-mcp");
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__gitlab__get_merge_request",
          "mcp__plugin_omc_t__lsp_hover",
          "mcp__docs__get_type_info",
          "mcp__atlassian__getJiraIssue",
          "mcp__atlassian__getTransitionsForJiraIssue",
          "mcp__atlassian__searchJiraIssuesUsingJql",
          "mcp__atlassian__getConfluencePageFooterComments"
        })
    void letsReadWhoseNameHoldsWriteVerbThrough(String tool) {
      assertThat(ReadOnlyTools.MCP_WRITES)
          .noneMatch(glob ->
              Pattern.compile(Pattern.quote(glob).replace("*", "\\E.*\\Q"))
                  .matcher(tool)
                  .matches());
    }
  }

  @Nested
  class WriteRefusal {
    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__gitlab__create_merge_request",
          "mcp__gitlab__update_merge_request",
          "mcp__gitlab__merge_merge_request",
          "mcp__gitlab__delete_branch",
          "mcp__gitlab__post_note"
        })
    void neverAllowsWriteOfTheServerWhoseReadsAreAllowed(String tool) {

      assertThat(allowed)
          .noneMatch(glob ->
              Pattern.compile(Pattern.quote(glob).replace("*", "\\E.*\\Q"))
                  .matcher(tool)
                  .matches());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__gitlab__save_note",
          "mcp__gitlab__create_note",
          "mcp__gitlab__resolve_discussions"
        })
    void refusesWriteWhoseNameHoldsDiscussionsOrNotes(String tool) {
      assertThat(ReadOnlyTools.MCP_WRITES)
          .anyMatch(glob ->
              Pattern.compile(Pattern.quote(glob).replace("*", "\\E.*\\Q"))
                  .matcher(tool)
                  .matches());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__jagt-orchestrator__press",
          "mcp__plugin_acme_browser__click",
          "mcp__plugin_acme_browser__press_key",
          "mcp__gitlab__push_files"
        })
    void refusesPressAndClickOfAnyServer(String tool) {
      assertThat(ReadOnlyTools.MCP_WRITES)
          .anyMatch(glob ->
              Pattern.compile(Pattern.quote(glob).replace("*", "\\E.*\\Q"))
                  .matcher(tool)
                  .matches());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__plugin_omc_t__state_clear",
          "mcp__plugin_omc_t__notepad_write_manual",
          "mcp__plugin_omc_t__lsp_rename",
          "mcp__plugin_acme_browser__new_page",
          "mcp__gitlab__save_note",
          "mcp__x__getAndDeleteIssue",
          "mcp__x__getOrCreateSession",
          "mcp__x__get-delete"
        })
    void refusesWriteNamedByItsVerbMidNameToo(String tool) {
      assertThat(ReadOnlyTools.MCP_WRITES)
          .anyMatch(glob ->
              Pattern.compile(Pattern.quote(glob).replace("*", "\\E.*\\Q"))
                  .matcher(tool)
                  .matches());
    }
  }

  @Nested
  class TrackerWriteCalls {
    private final ReadScopes scopes = new ReadScopes();
    private final ReadOnlyTools tools =
        new ReadOnlyTools(
            mock(McpHealth.class), AssistantProperties.empty(), scopes, hookEndpoint().build());

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__acme-jira__addCommentToJiraIssue",
          "mcp__acme-jira__transitionJiraIssue",
          "mcp__acme-jira__jira_add_comment",
          "mcp__acme-jira__jira_transition_issue",
          "mcp__acme-jira__getTransitionsForJiraIssue"
        })
    void letsTheNamedConnectorsCommentAndTransitionToolsThroughOnTrackerWrite(String tool) {
      tools.fence(
          "f1",
          new ReadScope(List.of(), TrackerWriteFence.allowedOf("acme-jira"), false),
          AssistantCallKind.TRACKER_WRITE);

      Optional<String> refusal =
          ReadGate.refusal(scopes.ask("f1").orElseThrow(), tool, Map.of(), null);

      assertThat(refusal).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__acme-jira__deleteComment",
          "mcp__acme-jira__jira_delete_comment",
          "mcp__acme-jira__editComment",
          "mcp__acme-jira__updateComment",
          "mcp__acme-jira__removeTransition",
          "mcp__acme-jira__editJiraIssue",
          "mcp__acme-jira__createJiraIssue",
          "mcp__acme-jira__assignJiraIssue",
          "mcp__other__addCommentToJiraIssue",
          "mcp__other__transitionJiraIssue",
          "mcp__other__jira_add_comment"
        })
    void refusesEveryOtherWriteAndTheCommentToolOfOtherConnectorOnTrackerWrite(String tool) {
      tools.fence(
          "f1",
          new ReadScope(List.of(), TrackerWriteFence.allowedOf("acme-jira"), false),
          AssistantCallKind.TRACKER_WRITE);

      Optional<String> refusal =
          ReadGate.refusal(scopes.ask("f1").orElseThrow(), tool, Map.of(), null);

      assertThat(refusal).isPresent();
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "mcp__acme-jira__addCommentToJiraIssue",
          "mcp__acme-jira__transitionJiraIssue",
          "mcp__acme-jira__jira_add_comment"
        })
    void refusesTheCommentToolOnTicketReadWhateverItsServer(String tool) {
      tools.fence(
          "f1",
          new ReadScope(List.of(), List.of("mcp__acme-jira__get*"), false),
          AssistantCallKind.TICKET_READ);

      Optional<String> refusal =
          ReadGate.refusal(scopes.ask("f1").orElseThrow(), tool, Map.of(), null);

      assertThat(refusal).isPresent();
    }
  }

  @Nested
  class FencedRunCalls {
    private final ReadScopes scopes = spy(new ReadScopes());
    private final ReadOnlyTools tools =
        new ReadOnlyTools(
            mock(McpHealth.class), AssistantProperties.empty(), scopes, hookEndpoint().build());

    @Test
    void putsEveryCallOfFencedRunToJagtAndRefusesItWhenJagtCannotAnswer() {
      ReadScope scope = new ReadScope(List.of(), List.of("StructuredOutput"), false);

      List<String> settings = tools.fence("f1", scope, AssistantCallKind.TICKET_READ);

      assertThat(settings.getFirst()).isEqualTo("--settings");
      assertThat(settings.get(1))
          .contains("PreToolUse", "http://127.0.0.1:8290/api/agent/read/f1", "exit 2");
      assertThat(scopes.ask("f1")).contains(scope.withWrites(ReadOnlyTools.MCP_WRITES));
    }

    @Test
    void reportsEveryToolResultOfFencedRunToJagtAndNeverRefusesOnFailure() {

      List<String> settings =
          tools.fence(
              "f1", new ReadScope(List.of(), List.of(), false), AssistantCallKind.TICKET_READ);

      assertThat(settings.get(1))
          .contains("PostToolUse", "wc -c >> ", "jagt-read-f1.sizes", "|| true");
    }

    @Test
    void saysFenceNoCallReachedHeldNothing() {
      tools.fence("f1", new ReadScope(List.of(), List.of(), false), AssistantCallKind.TICKET_READ);

      assertThat(tools.lift("f1")).contains("no call reached the read gate");
    }

    @Test
    void tellsTheMasterReviewRunToAnswerNowAfterTwelveCalls() {
      tools.fence(
          "f1", new ReadScope(List.of(), List.of(), false), AssistantCallKind.MASTER_REVIEW);

      verify(scopes).answerNowAfter("f1", 12);
    }

    @Test
    void liftsTheFenceSoNoLaterCallPassesUnderIt() {
      tools.fence("f1", new ReadScope(List.of(), List.of(), false), AssistantCallKind.TICKET_READ);

      tools.lift("f1");

      assertThat(scopes.ask("f1")).isEmpty();
    }

    @Test
    void namesEveryCallTheFencedRunMade() {
      tools.fence("f1", new ReadScope(List.of(), List.of(), false), AssistantCallKind.TICKET_READ);
      scopes.hear("f1", "mcp__acme__get_issue", "ABC-42");

      assertThat(tools.calls("f1")).containsExactly("mcp__acme__get_issue ABC-42");
    }

    @Test
    void countsTheCallsTheFenceRefusedOfTheRun() {
      tools.fence("f1", new ReadScope(List.of(), List.of(), false), AssistantCallKind.TICKET_READ);
      tools.fence("f2", new ReadScope(List.of(), List.of(), false), AssistantCallKind.TICKET_READ);
      scopes.refuse("f1");
      scopes.refuse("f1");

      assertThat(tools.refusals("f1")).isEqualTo(2);
      assertThat(tools.refusals("f2")).isZero();
    }
  }
}
