package dev.jagt.orchestrator.adapter.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstanceCommandTest {

  private final HostMachine host = mock(HostMachine.class);
  private final ByteArrayOutputStream out = new ByteArrayOutputStream();
  private final ByteArrayOutputStream err = new ByteArrayOutputStream();
  private final InstanceCommand command =
      new InstanceCommand(
          host,
          new FakeClock(),
          new PrintStream(out, true, StandardCharsets.UTF_8),
          new PrintStream(err, true, StandardCharsets.UTF_8));

  @Test
  void printsTheUsageAndExitsTwoForAnythingButStartOrStopWithName() {
    assertThat(command.run(List.of("restart", "t1"))).isEqualTo(2);
    assertThat(command.run(List.of("start"))).isEqualTo(2);
    assertThat(err.toString(StandardCharsets.UTF_8)).contains("usage: instance start|stop <name>");
  }

  @Test
  void refusesTheLiveInstanceForBothCommands() {
    assertThat(command.run(List.of("start", "live"))).isEqualTo(1);
    assertThat(command.run(List.of("stop", "live"))).isEqualTo(1);
    assertThat(err.toString(StandardCharsets.UTF_8)).contains("'live' is the human's own instance");
  }

  @Test
  void refusesNameThatIsNotValidInstanceName() {
    assertThat(command.run(List.of("start", "../x"))).isEqualTo(1);
    assertThat(err.toString(StandardCharsets.UTF_8)).contains("orchestrator.instance '../x'");
  }

  @Test
  void usesTheHomeFolderWhenInNamesNoFolder(@TempDir Path home) {
    when(host.home()).thenReturn(home);

    assertThat(command.run(List.of("stop", "t1", "--in"))).isZero();
  }

  @Test
  void refusesStartWhenTheCopysFolderIsThere(@TempDir Path parent) throws Exception {
    Files.createDirectories(parent.resolve("t1"));

    assertThat(command.run(List.of("start", "t1", "--in", parent.toString()))).isEqualTo(1);
    assertThat(err.toString(StandardCharsets.UTF_8)).contains("stop 't1' first");
  }

  @Test
  void refusesStartThatIsNotRunFromJar(@TempDir Path parent) {
    when(host.jar()).thenReturn(Optional.empty());

    assertThat(command.run(List.of("start", "t1", "--in", parent.toString()))).isEqualTo(1);
    assertThat(err.toString(StandardCharsets.UTF_8)).contains("run from the staged jar");
  }

  @Test
  void startsCopyPrintingItsPortAndStopsItLeavingNothing(@TempDir Path parent) throws Exception {
    when(host.jar()).thenReturn(Optional.of(FakeBoard.jar(parent.resolve("fake.jar"))));
    Path copies = Files.createDirectories(parent.resolve("copies"));

    int started = command.run(List.of("start", "t1", "--in", copies.toString()));
    int port = Integer.parseInt(out.toString(StandardCharsets.UTF_8).strip());
    long pid = Long.parseLong(Files.readString(copies.resolve("t1/pid")).strip());
    int stopped = command.run(List.of("stop", "t1", "--in", copies.toString()));

    assertThat(started).isZero();
    assertThat(port).isPositive().isNotEqualTo(8290);
    assertThat(stopped).isZero();
    assertThat(ProcessHandle.of(pid).filter(ProcessHandle::isAlive)).isEmpty();
    assertThat(copies.resolve("t1")).doesNotExist();
  }

  @Test
  void putsTheCopiesUnderTheHomesJagtInstancesFolderWhenNoFolderIsNamed(@TempDir Path home)
      throws Exception {
    when(host.home()).thenReturn(home);
    when(host.jar()).thenReturn(Optional.of(FakeBoard.jar(home.resolve("fake.jar"))));

    command.run(List.of("start", "t1"));

    try {
      assertThat(home.resolve(".jagt/instances/t1/pid")).exists();
    } finally {
      command.run(List.of("stop", "t1"));
    }
  }
}
