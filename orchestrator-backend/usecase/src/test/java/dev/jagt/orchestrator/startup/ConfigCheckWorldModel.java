package dev.jagt.orchestrator.startup;

import static dev.jagt.orchestrator.startup.StartupConfigWorldModel.startupConfig;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.source.keys.SpringReadKeys;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import java.nio.file.Path;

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
}
