package dev.jagt.orchestrator.adapter.agent;

import static dev.jagt.orchestrator.adapter.agent.TestHookEndpointBuilder.hookEndpoint;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.declared.EndpointProperties;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HookEndpointTest {

  @Test
  void namesTheWorktreeSoReportIdentifiesItsTaskWithoutReadingAnyPayload() {
    String command = hookEndpoint().build().command(Path.of("/wt/ABC-1-proj"), "waiting");

    assertThat(command)
        .contains(
            "-H 'X-Working-Directory: /wt/ABC-1-proj'",
            "'http://127.0.0.1:8290/api/agent/session/waiting'");
  }

  @Test
  void reportsNothingBackToTheSessionWhenTheBackendIsNotListening() {
    String command = hookEndpoint().build().command(Path.of("/wt/ABC-1-proj"), "gone");

    assertThat(command).endsWith("|| true");
  }

  @Test
  void namesTheSessionStartFromTheProcessEnvironmentSoRestartedSessionsHookStillNamesItsOwn() {
    String command = hookEndpoint().build().command(Path.of("/wt/ABC-1-proj"), "waiting");

    assertThat(command).contains("-H \"X-Session-Start: ${JAGT_SESSION_START}\"");
  }

  @Tag("scenario:config-keys/an-address-left-unset-follows-the-running-port")
  @Test
  void followsTheRunningPortWhenNoAddressIsWritten() {
    HookEndpoint hooks = hookEndpoint().withPort(9111).build();

    assertThat(hooks.promptCommand(Path.of("/wt/ABC-1-proj")))
        .contains("'http://127.0.0.1:9111/api/agent/session/prompt'");
    assertThat(hooks.readGateUrl("f1")).isEqualTo("http://127.0.0.1:9111/api/agent/read/f1");
  }

  @Tag("scenario:config-keys/a-written-address-wins")
  @Test
  void keepsTheWrittenAddressesWhateverThePortIs() {
    HookEndpoint hooks =
        new HookEndpoint(
            new EndpointProperties(
                null, "http://hook.example.invalid/session", "http://gate.example.invalid/agent"),
            9111,
            FakeHost.machine());

    assertThat(hooks.promptCommand(Path.of("/wt/ABC-1-proj")))
        .contains("'http://hook.example.invalid/session/prompt'");
    assertThat(hooks.readGateUrl("f1")).isEqualTo("http://gate.example.invalid/agent/read/f1");
  }
}
