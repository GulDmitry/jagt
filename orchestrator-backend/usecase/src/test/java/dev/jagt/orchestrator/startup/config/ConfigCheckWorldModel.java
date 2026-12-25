package dev.jagt.orchestrator.startup.config;

import static dev.jagt.orchestrator.startup.StartupConfigWorldModel.startupConfig;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.source.keys.SpringReadKeys;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.startup.StartupConfigWorldModel;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public final class ConfigCheckWorldModel {

  private final TaskWindows sessions = mock(TaskWindows.class);
  private final ConfigCheck check;

  public ConfigCheckWorldModel(Path root) {
    StartupConfigWorldModel config = startupConfig().withRoot(root);
    check =
        new ConfigCheck(
            config.build(mock(AgentTranscript.class)),
            config.paths(),
            sessions,
            new WorkingDirHost(root),
            new SpringReadKeys());
  }

  public TaskWindows sessions() {
    return sessions;
  }

  public ConfigCheck check() {
    return check;
  }

  private record WorkingDirHost(Path workingDir) implements HostMachine {

    @Override
    public String osName() {
      throw new UnsupportedOperationException();
    }

    @Override
    public Path home() {
      throw new UnsupportedOperationException();
    }

    @Override
    public Path temp() {
      throw new UnsupportedOperationException();
    }

    @Override
    public List<Path> toolStateDirs() {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<String> env(String name) {
      throw new UnsupportedOperationException();
    }

    @Override
    public boolean onPath(String name) {
      throw new UnsupportedOperationException();
    }

    @Override
    public String resolve(String name) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<Path> jar() {
      throw new UnsupportedOperationException();
    }

    @Override
    public List<Path> applicationDirs() {
      throw new UnsupportedOperationException();
    }

    @Override
    public Limits limits() {
      throw new UnsupportedOperationException();
    }
  }
}
