package dev.jagt.orchestrator.surface.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.agent.ToolGateEnvelope;
import dev.jagt.orchestrator.service.gate.ReadScopes;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReadGateControllerRefusalCountTest {

  private final ToolGateEnvelope envelope = mock(ToolGateEnvelope.class);

  @ParameterizedTest
  @ValueSource(strings = {"WebFetch", "Write", "mcp__acme__save_note"})
  void countsOneRefusalWhenToolTheReadWasNotGivenIsCalled(String tool) {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("mcp__acme__get*"), false));

    new ReadGateController(scopes, envelope)
        .gate("f1", new ReadGateController.ToolCall(tool, Map.of(), "/tmp"));

    assertThat(scopes.refusals("f1")).isEqualTo(1);
  }

  @Test
  void countsOneRefusalWhenFileOutsideTheReadsRootsIsRead() {
    ReadScopes scopes = new ReadScopes();
    scopes.open(
        "f1", new ReadScope(List.of(Path.of("/wt/ABC-1")), List.of("StructuredOutput"), false));

    new ReadGateController(scopes, envelope)
        .gate(
            "f1",
            new ReadGateController.ToolCall("Read", Map.of("file_path", "/other/notes.md"), "/wt"));

    assertThat(scopes.refusals("f1")).isEqualTo(1);
  }

  @Test
  void countsOneRefusalWhenCallUnderTheFenceCannotBeRead() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("Read"), false));

    new ReadGateController(scopes, envelope).gate("f1", null);

    assertThat(scopes.refusals("f1")).isEqualTo(1);
  }

  @Test
  void countsNoRefusalForToolTheReadWasGiven() {
    ReadScopes scopes = new ReadScopes();
    scopes.open("f1", new ReadScope(List.of(), List.of("mcp__acme__get*"), false));

    new ReadGateController(scopes, envelope)
        .gate("f1", new ReadGateController.ToolCall("mcp__acme__get_issue", Map.of(), "/tmp"));

    assertThat(scopes.refusals("f1")).isZero();
  }
}
