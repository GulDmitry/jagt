package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrHome;
import dev.jagt.orchestrator.adapter.host.ProcessTable;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** The screen showing a session: opened where no client of the session runs. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrViewer {

  private static final Duration ANSWER_WITHIN = Duration.ofSeconds(20);

  private final HerdrHome home;
  private final Processes processes;
  private final TerminalDriver terminalDriver;

  void ensure(String session, String dedicatedTitle, Path viewerDir) {
    if (!attached(session)) {
      terminalDriver.openViewer(home.attachCommand(session), dedicatedTitle, viewerDir);
    }
  }

  /** A client is a process whose own executable is herdr, never a terminal holding its command. */
  private boolean attached(String session) {
    var table = processes.run(null, ANSWER_WITHIN, ProcessTable.commandLines());
    if (table.exitCode() != 0) {
      throw new PortFailure("ps failed (exit " + table.exitCode() + ")");
    }
    List<String> command = home.attachCommand(session);
    List<String> attach = command.subList(command.size() - 3, command.size());
    String executable = baseName(command.get(command.size() - 4));
    return table
        .stdout()
        .lines()
        .map(line -> List.of(line.trim().split("\\s+")))
        .anyMatch(words ->
            words.size() > attach.size()
                && baseName(words.get(0)).equals(executable)
                && words.subList(1, 1 + attach.size()).equals(attach));
  }

  private static String baseName(String path) {
    return Path.of(path).getFileName().toString();
  }
}
