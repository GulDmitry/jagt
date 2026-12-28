package dev.jagt.orchestrator.adapter.instance;

import dev.jagt.orchestrator.adapter.host.StartEnvironment;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.layout.Instance;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Starts the staged jar as one isolated copy: its own folder, a free loopback port, a config that
 * opens no window, shows no banner and reaches no tracker or code host. Returns once the board
 * answers {@code /state}; a copy that does not is ended and its folder removed.
 */
@RequiredArgsConstructor
@Slf4j
final class CopyStart {

  private static final Duration READY = Duration.ofMinutes(2);
  private static final Duration POLL = Duration.ofMillis(500);
  private static final String CONFIG =
      """
      orchestrator:
        terminal: none
        notifier: none
        multiplexer: tmux
        supervisor: none
        codeHost: none
        onStop: end
        tracker:
          mode: off
        roles:
          master:
            mode: "off"
            mine: []
      """;

  private final ChildProcesses processes;
  private final Path jar;
  private final CopyStop stop;
  private final Clock clock;

  int start(Instance copy, CopyFolder folder) throws IOException, InterruptedException {
    Files.createDirectories(folder.dir());
    Files.writeString(folder.config(), CONFIG);
    int port = freePort();
    Process child = processes.spawnDetached(launch(copy, folder, port));
    Files.writeString(folder.pidFile(), child.pid() + "\n");
    if (!answers(child, port)) {
      String output = Files.exists(folder.output()) ? Files.readString(folder.output()) : "";
      stop.stop(copy, folder);
      throw new IOException(
          "copy '" + copy.name() + "' did not answer /state on port " + port + ":\n" + output);
    }
    Files.writeString(folder.portFile(), port + "\n");
    return port;
  }

  private ProcessBuilder launch(Instance copy, CopyFolder folder, int port) {
    List<String> command =
        List.of(
            ProcessHandle.current().info().command().orElse("java"),
            "-jar",
            jar.toString(),
            "--orchestrator.instance=" + copy.name(),
            "--orchestrator.data=" + folder.data(),
            "--orchestrator.state-file=" + folder.data().resolve("jagt").resolve("state.json"),
            "--orchestrator.config-file=" + folder.config(),
            "--server.port=" + port);
    return StartEnvironment.defaults()
        .without("ORCHESTRATOR_", "JAGT__", "LOG_FILE")
        .builder(command)
        .redirectErrorStream(true)
        .redirectOutput(ProcessBuilder.Redirect.to(folder.output().toFile()));
  }

  private static int freePort() throws IOException {
    try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      return socket.getLocalPort();
    }
  }

  private boolean answers(Process child, int port) throws InterruptedException {
    Instant deadline = clock.instant().plus(READY);
    while (clock.instant().isBefore(deadline)) {
      if (Thread.interrupted()) {
        throw new InterruptedException("copy start interrupted");
      }
      if (status(port) == HttpURLConnection.HTTP_OK) {
        return true;
      }
      if (child.waitFor(POLL.toMillis(), TimeUnit.MILLISECONDS)) {
        return false;
      }
    }
    return false;
  }

  private static int status(int port) {
    try {
      HttpURLConnection connection =
          (HttpURLConnection)
              URI.create("http://127.0.0.1:" + port + "/state").toURL().openConnection();
      connection.setConnectTimeout((int) POLL.toMillis());
      connection.setReadTimeout((int) Duration.ofSeconds(5).toMillis());
      try {
        return connection.getResponseCode();
      } finally {
        connection.disconnect();
      }
    } catch (IOException e) {
      log.atDebug()
          .setMessage("copy not answering yet")
          .addKeyValue("port", port)
          .addKeyValue("cause", e.toString())
          .log();
      return -1;
    }
  }
}
