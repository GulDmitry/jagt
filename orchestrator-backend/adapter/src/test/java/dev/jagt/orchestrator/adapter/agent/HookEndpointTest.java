package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class HookEndpointTest {

  @Test
  void namesTheWorktreeSoReportIdentifiesItsTaskWithoutReadingAnyPayload() {
    String command =
        new HookEndpoint(
                "http://127.0.0.1:8290/api/agent/session",
                "http://127.0.0.1:8290/api/agent",
                FakeHost.machine())
            .command(Path.of("/wt/ABC-1-proj"), "waiting");

    assertThat(command)
        .contains(
            "-H 'X-Working-Directory: /wt/ABC-1-proj'",
            "'http://127.0.0.1:8290/api/agent/session/waiting'");
  }

  @Test
  void reportsNothingBackToTheSessionWhenTheBackendIsNotListening() {
    String command =
        new HookEndpoint(
                "http://127.0.0.1:8290/api/agent/session",
                "http://127.0.0.1:8290/api/agent",
                FakeHost.machine())
            .command(Path.of("/wt/ABC-1-proj"), "gone");

    assertThat(command).endsWith("|| true");
  }

  @Test
  void namesTheSessionStartFromTheProcessEnvironmentSoRestartedSessionsHookStillNamesItsOwn() {
    String command =
        new HookEndpoint(
                "http://127.0.0.1:8290/api/agent/session",
                "http://127.0.0.1:8290/api/agent",
                FakeHost.machine())
            .command(Path.of("/wt/ABC-1-proj"), "waiting");

    assertThat(command).contains("-H \"X-Session-Start: ${JAGT_SESSION_START}\"");
  }
}
