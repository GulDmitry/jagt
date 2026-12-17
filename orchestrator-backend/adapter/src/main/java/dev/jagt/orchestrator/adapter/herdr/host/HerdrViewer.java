package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrHome;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collections;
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

  /** Whether a client of the session is running on this machine, as the process table shows. */
  private boolean attached(String session) {
    var table = processes.run(null, ANSWER_WITHIN, List.of("ps", "-A", "-o", "command="));
    if (table.exitCode() != 0) {
      throw new PortFailure("ps failed (exit " + table.exitCode() + ")");
    }
    List<String> attach = List.of("session", "attach", session);
    return table
        .stdout()
        .lines()
        .map(line -> List.of(line.trim().split("\\s+")))
        .anyMatch(words -> Collections.indexOfSubList(words, attach) >= 0);
  }
}
