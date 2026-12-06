package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

final class WakeLock {

  private final StandConsole console;
  private final SystemHost host;

  WakeLock(StandConsole console, SystemHost host) {
    this.console = console;
    this.host = host;
  }

  Optional<Process> holdAwake(Path root) {
    Optional<List<String>> command =
        StandShell.awakeCommand(host.osName(), ProcessHandle.current().pid(), WakeLock::onPath);
    String run = "stand run " + root.getFileName();
    if (command.isEmpty()) {
      console.line(
          run
              + " holds no wake lock: no caffeinate or systemd-inhibit here, the host may sleep"
              + " mid-run");
      return Optional.empty();
    }
    try {
      Process lock =
          new ChildProcesses()
              .spawn(
                  new ProcessBuilder(command.get())
                      .redirectErrorStream(true)
                      .redirectOutput(ProcessBuilder.Redirect.DISCARD));
      console.line(run + " holds a wake lock: " + command.get().getFirst());
      return Optional.of(lock);
    } catch (IOException e) {
      console.line(run + " holds no wake lock: " + e.getMessage());
      return Optional.empty();
    }
  }

  private static boolean onPath(String name) {
    return Stream.of(System.getenv().getOrDefault("PATH", "").split(File.pathSeparator))
        .anyMatch(dir -> Files.isExecutable(Path.of(dir).resolve(name)));
  }
}
