package dev.jagt.orchestrator.adapter.tmux.host;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.adapter.terminal.ShellWords;
import dev.jagt.orchestrator.port.terminal.CommandWindows;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(
    name = "orchestrator.multiplexer",
    havingValue = "tmux",
    matchIfMissing = true)
@RequiredArgsConstructor
public class TmuxCommandWindows implements CommandWindows {

  private final TmuxSessions sessions;
  private final TmuxOpening opening;

  @Override
  public void openCommandWindow(
      String session, String dedicatedTitle, String name, List<String> command) {
    List<String> resolved = new ArrayList<>(command);
    resolved.set(0, Executables.resolve(command.getFirst()));
    synchronized (sessions.lock()) {
      opening.openShown(
          session,
          dedicatedTitle,
          name,
          sessions.environment().viewerDir(),
          ShellWords.joined(resolved));
    }
  }

  @Override
  public void openShellWindow(
      String session, String dedicatedTitle, String name, Path cwd, String command) {
    synchronized (sessions.lock()) {
      opening.openShown(session, dedicatedTitle, name, cwd, command);
    }
  }
}
