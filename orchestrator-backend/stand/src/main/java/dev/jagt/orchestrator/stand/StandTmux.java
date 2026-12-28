package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.adapter.host.RunningProcesses;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class StandTmux {

  private StandTmux() {}

  static void kill(Path root) {
    for (Path socket : sockets(root)) {
      List<ProcessHandle> panes =
          StandShell.run(
                  root,
                  List.of("tmux", "-S", socket.toString(), "list-panes", "-a", "-F", "#{pane_pid}"))
              .output()
              .lines()
              .map(String::strip)
              .filter(pid -> pid.matches("\\d+"))
              .flatMap(pid -> RunningProcesses.handle(Long.parseLong(pid)).stream())
              .toList();
      StandShell.run(root, List.of("tmux", "-S", socket.toString(), "kill-server"));
      panes.forEach(StandShell::stopTree);
    }
  }

  static String windows(Path root) {
    return sockets(root).stream()
        .map(socket -> windowsOf(root, socket))
        .collect(Collectors.joining(" "));
  }

  private static String windowsOf(Path root, Path socket) {
    return StandShell.run(
            root,
            List.of("tmux", "-S", socket.toString(), "list-windows", "-a", "-F", "#{window_name}"))
        .output()
        .strip()
        .replace('\n', ' ');
  }

  static String screens(Path root) {
    StringBuilder screens = new StringBuilder();
    for (Path socket : sockets(root)) {
      String windows =
          StandShell.run(
                  root,
                  List.of(
                      "tmux",
                      "-S",
                      socket.toString(),
                      "list-windows",
                      "-a",
                      "-F",
                      "#{session_name}:#{window_index} #{window_name}"))
              .output();
      windows
          .lines()
          .map(line -> line.split(" ", 2))
          .forEach(window -> appendScreen(screens, root, socket, window));
    }
    return screens.toString();
  }

  private static void appendScreen(
      StringBuilder screens, Path root, Path socket, String... window) {
    screens
        .append("=== ")
        .append(String.join(" ", window))
        .append('\n')
        .append(
            StandShell.run(
                    root,
                    List.of(
                        "tmux",
                        "-S",
                        socket.toString(),
                        "capture-pane",
                        "-p",
                        "-S",
                        "-300",
                        "-t",
                        window[0]))
                .output());
  }

  private static List<Path> sockets(Path root) {
    Path tmux = root.resolve("tmux");
    if (!Files.isDirectory(tmux)) {
      return List.of();
    }
    try (Stream<Path> sockets = Files.list(tmux)) {
      return sockets.map(dir -> dir.resolve("default")).filter(Files::exists).toList();
    } catch (IOException e) {
      throw new StandFailure("cannot list " + tmux, e);
    }
  }
}
