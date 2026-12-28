package dev.jagt.orchestrator.surface.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.ToolGateEnvelope;
import dev.jagt.orchestrator.service.gate.ReadScopes;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReadGateControllerTest {

  private final ToolGateEnvelope envelope = mock(ToolGateEnvelope.class);

  ReadGateControllerTest() {
    when(envelope.denial(any())).thenReturn(Map.of("hookSpecificOutput", "deny"));
    when(envelope.advice(any())).thenReturn(Map.of("hookSpecificOutput", "advice"));
  }

  @Test
  void refusesCallUnderFenceNoReadHolds() {
    var answered =
        new ReadGateController(new ReadScopes(), envelope)
            .gate(
                "gone", new ReadGateController.ToolCall("mcp__acme__get_issue", Map.of(), "/tmp"));

    assertThat(answered.getBody())
        .extractingByKey("hookSpecificOutput")
        .asString()
        .contains("deny");
  }

  @Test
  void refusesToolTheHeldReadWasNotGiven() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("mcp__acme__get*"), false));

    var answered =
        new ReadGateController(scopes, envelope)
            .gate("f1", new ReadGateController.ToolCall("WebFetch", Map.of(), "/tmp"));

    assertThat(answered.getBody())
        .extractingByKey("hookSpecificOutput")
        .asString()
        .contains("deny");
  }

  @Test
  void marksTheFenceRefusedOnceToolIsRefusedUnderIt() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("mcp__acme__get*"), false));

    new ReadGateController(scopes, envelope)
        .gate("f1", new ReadGateController.ToolCall("WebFetch", Map.of(), "/tmp"));

    assertThat(scopes.refusals("f1")).isEqualTo(1);
  }

  @Test
  void answersToolTheReadWasGivenWithNothing() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("mcp__acme__get*"), false));

    var answered =
        new ReadGateController(scopes, envelope)
            .gate("f1", new ReadGateController.ToolCall("mcp__acme__get_issue", Map.of(), "/tmp"));

    assertThat(answered.getBody()).isNull();
  }

  @Test
  void adviceAnsweringNowGoesToTheCallReachingTheCountAndToNoOtherCall() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("Read"), false));
    scopes.answerNowAfter("f1", 2);
    ReadGateController gate = new ReadGateController(scopes, envelope);
    var call = new ReadGateController.ToolCall("Read", Map.of(), "/tmp");

    var first = gate.gate("f1", call);
    var second = gate.gate("f1", call);
    var third = gate.gate("f1", call);

    assertThat(first.getBody()).isNull();
    assertThat(second.getBody()).containsEntry("hookSpecificOutput", "advice");
    assertThat(third.getBody()).isNull();
  }

  @Test
  void refusesTheCallReachingTheCountInsteadOfAdvisingIt() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("Read"), false));
    scopes.answerNowAfter("f1", 1);

    var answered =
        new ReadGateController(scopes, envelope)
            .gate("f1", new ReadGateController.ToolCall("WebFetch", Map.of(), "/tmp"));

    assertThat(answered.getBody()).containsEntry("hookSpecificOutput", "deny");
  }

  @Test
  void marksTheFenceAsHeardOnceCallAsksUnderIt() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("StructuredOutput"), false));

    new ReadGateController(scopes, envelope)
        .gate("f1", new ReadGateController.ToolCall("StructuredOutput", Map.of(), "/tmp"));

    assertThat(scopes.close("f1")).isTrue();
  }

  @Test
  void keepsEachCallItJudgesSoTheReadsSourcesAreTheRunsOwn() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("mcp__acme__get*"), false));

    new ReadGateController(scopes, envelope)
        .gate(
            "f1",
            new ReadGateController.ToolCall(
                "mcp__acme__get_issue", Map.of("issueIdOrKey", "ABC-42"), "/tmp"));

    assertThat(scopes.heard("f1")).containsExactly("mcp__acme__get_issue {issueIdOrKey=ABC-42}");
  }
}
