package dev.jagt.orchestrator.adapter.process;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.jagt.orchestrator.task.session.Session;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:session-host/a-long-command")
class CommandsInFlightTest {

  @Test
  void namesTheCommandTheAgentStartedAndNotTheShellThatRanIt() throws IOException {
    Process agent = new ProcessBuilder("sh", "-c", "sleep 30; echo done").start();
    try {
      Optional<Session.Command> found =
          await().until(() -> CommandsInFlight.under(List.of(agent.pid()), 1), Optional::isPresent);

      assertThat(found.orElseThrow().executable()).isEqualTo("sleep");
      assertThat(found.orElseThrow().startedAt()).isPositive();
    } finally {
      agent.descendants().forEach(ProcessHandle::destroyForcibly);
      agent.destroyForcibly();
    }
  }

  @Test
  void ignoresHelperStartedBeforeTheAgentsLastSign() throws IOException {
    Process agent = new ProcessBuilder("sh", "-c", "sleep 30; echo done").start();
    try {
      await().until(() -> agent.descendants().findAny().isPresent());

      assertThat(CommandsInFlight.under(List.of(agent.pid()), Long.MAX_VALUE / 2)).isEmpty();
    } finally {
      agent.descendants().forEach(ProcessHandle::destroyForcibly);
      agent.destroyForcibly();
    }
  }

  @Test
  void tellsNothingOfSessionThatSignedNothing() throws IOException {
    Process agent = new ProcessBuilder("sh", "-c", "sleep 30; echo done").start();
    try {
      await().until(() -> agent.descendants().findAny().isPresent());

      assertThat(CommandsInFlight.under(List.of(agent.pid()), 0)).isEmpty();
    } finally {
      agent.descendants().forEach(ProcessHandle::destroyForcibly);
      agent.destroyForcibly();
    }
  }

  @Test
  void findsNoCommandWhereTheAgentRunsNone() throws IOException {
    Process agent = new ProcessBuilder("sleep", "30").start();
    try {
      assertThat(CommandsInFlight.under(List.of(agent.pid()), 1)).isEmpty();
    } finally {
      agent.destroyForcibly();
    }
  }
}
