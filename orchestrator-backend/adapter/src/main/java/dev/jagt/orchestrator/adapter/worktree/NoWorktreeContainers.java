package dev.jagt.orchestrator.adapter.worktree;

import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "orchestrator", name = "containers", havingValue = "none")
public class NoWorktreeContainers implements WorktreeContainers {

  @Override
  public Map<String, String> environment(Path worktree) {
    return Map.of();
  }

  @Override
  public Optional<Path> installCommands(Path worktree) {
    return Optional.empty();
  }

  @Override
  public void writeStackName(Path worktree) {}

  @Override
  public void stop(Path worktree) {}

  @Override
  public void suspend(Path worktree) {}

  @Override
  public Optional<String> startCommand() {
    return Optional.empty();
  }

  @Override
  public boolean starts(List<String> words) {
    return false;
  }

  @Override
  public boolean enters(List<String> words) {
    return false;
  }

  @Override
  public boolean runtimeDown(String output) {
    return false;
  }
}
