package dev.jagt.orchestrator.adapter.tmux.host;

import dev.jagt.orchestrator.adapter.terminal.SessionEnvironment;
import dev.jagt.orchestrator.adapter.tmux.TmuxReads;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Shared lock, collaborators and window lookup for tmux roles. */
@Service
@ConditionalOnProperty(
    name = "orchestrator.multiplexer",
    havingValue = "tmux",
    matchIfMissing = true)
@RequiredArgsConstructor
public final class TmuxSessions {

  static final Duration TIMEOUT = Duration.ofSeconds(20);

  private final Object lock = new Object();
  private final Processes processRunner;
  private final TmuxReads reads;
  private final SessionEnvironment environment;
  private final TerminalDriver terminalDriver;

  Object lock() {
    return lock;
  }

  Processes processes() {
    return processRunner;
  }

  TerminalDriver terminal() {
    return terminalDriver;
  }

  TmuxReads reads() {
    return reads;
  }

  SessionEnvironment environment() {
    return environment;
  }

  List<String> tmux(String... args) {
    return reads.argv(args);
  }

  Optional<TmuxReads.Window> findWindow(String session, String taskId) {
    return reads.windows(session).stream()
        .filter(window -> window.name().equals(taskId))
        .findFirst();
  }

  Optional<String> find(String session, String taskId) {
    return findWindow(session, taskId).map(TmuxReads.Window::id);
  }
}
