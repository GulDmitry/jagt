package dev.jagt.orchestrator.adapter.herdr.host;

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
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrCommandWindows implements CommandWindows {

  private final HerdrSessions sessions;

  @Override
  public void openCommandWindow(
      String session, String dedicatedTitle, String name, List<String> command) {
    List<String> resolved = new ArrayList<>(command);
    resolved.set(0, Executables.resolve(command.getFirst()));
    synchronized (sessions.lock()) {
      sessions.openShown(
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
      sessions.openShown(session, dedicatedTitle, name, cwd, command);
    }
  }
}
