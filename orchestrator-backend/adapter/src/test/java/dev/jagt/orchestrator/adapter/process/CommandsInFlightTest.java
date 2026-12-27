package dev.jagt.orchestrator.adapter.process;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.jagt.orchestrator.task.session.Session;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Tag("scenario:session-host/a-long-command")
class CommandsInFlightTest {

  @Test
  void namesTheCommandTheAgentStartedAndNotTheShellThatRanIt() throws Exception {
    Process agent = new ProcessBuilder("sh", "-c", "sleep 30; echo done").start();
    try {
      Optional<Session.Command> found =
          await().until(() -> CommandsInFlight.under(List.of(agent.pid()), 1), Optional::isPresent);

      assertThat(found.orElseThrow().executable()).isEqualTo("sleep");
      assertThat(found.orElseThrow().startedAt()).isPositive();
    } finally {
      List<ProcessHandle> kids = agent.descendants().toList();
      agent.destroyForcibly();
      kids.forEach(ProcessHandle::destroyForcibly);
      agent.waitFor();
      kids.forEach(kid -> kid.onExit().join());
    }
  }

  @Test
  void namesTheCommandAtTheEndOfTheChainAndNotTheShellsBetween() throws Exception {
    Process agent =
        new ProcessBuilder("sh", "-c", "sh -c 'sleep 30; echo inner'; echo outer").start();
    try {
      Optional<Session.Command> found =
          await()
              .until(
                  () -> CommandsInFlight.under(List.of(agent.pid()), 1),
                  command -> command.isPresent() && "sleep".equals(command.get().executable()));

      assertThat(found.orElseThrow().executable()).isEqualTo("sleep");
    } finally {
      List<ProcessHandle> kids = agent.descendants().toList();
      agent.destroyForcibly();
      kids.forEach(ProcessHandle::destroyForcibly);
      agent.waitFor();
      kids.forEach(kid -> kid.onExit().join());
    }
  }

  @Test
  void ignoresHelperStartedBeforeTheAgentsLastSign() throws Exception {
    Process agent = new ProcessBuilder("sh", "-c", "sleep 30; echo done").start();
    try {
      await().until(() -> agent.descendants().findAny().isPresent());

      assertThat(CommandsInFlight.under(List.of(agent.pid()), Long.MAX_VALUE / 2)).isEmpty();
    } finally {
      List<ProcessHandle> kids = agent.descendants().toList();
      agent.destroyForcibly();
      kids.forEach(ProcessHandle::destroyForcibly);
      agent.waitFor();
      kids.forEach(kid -> kid.onExit().join());
    }
  }

  @ParameterizedTest
  @CsvSource({"2000,true", "2001,false"})
  void countsCommandStartedUpToTwoSecondsBeforeTheLastSignBecauseTheStartClockIsCoarser(
      long signedAfterStart, boolean found) throws Exception {
    Process agent = new ProcessBuilder("sh", "-c", "sleep 30; echo done").start();
    try {
      ProcessHandle command =
          await().until(() -> agent.descendants().findFirst(), Optional::isPresent).get();
      long startedAt =
          await()
              .until(() -> command.info().startInstant(), Optional::isPresent)
              .get()
              .toEpochMilli();

      Optional<Session.Command> read =
          CommandsInFlight.under(List.of(agent.pid()), startedAt + signedAfterStart);

      assertThat(read.isPresent()).isEqualTo(found);
    } finally {
      List<ProcessHandle> kids = agent.descendants().toList();
      agent.destroyForcibly();
      kids.forEach(ProcessHandle::destroyForcibly);
      agent.waitFor();
      kids.forEach(kid -> kid.onExit().join());
    }
  }

  @Test
  void tellsNothingOfSessionThatSignedNothing() throws Exception {
    Process agent = new ProcessBuilder("sh", "-c", "sleep 30; echo done").start();
    try {
      await().until(() -> agent.descendants().findAny().isPresent());

      assertThat(CommandsInFlight.under(List.of(agent.pid()), 0)).isEmpty();
    } finally {
      List<ProcessHandle> kids = agent.descendants().toList();
      agent.destroyForcibly();
      kids.forEach(ProcessHandle::destroyForcibly);
      agent.waitFor();
      kids.forEach(kid -> kid.onExit().join());
    }
  }

  @Test
  void findsNoCommandWhereTheAgentRunsNone() throws Exception {
    Process agent = new ProcessBuilder("sleep", "30").start();
    try {
      assertThat(CommandsInFlight.under(List.of(agent.pid()), 1)).isEmpty();
    } finally {
      agent.destroyForcibly();
      agent.waitFor();
    }
  }
}
