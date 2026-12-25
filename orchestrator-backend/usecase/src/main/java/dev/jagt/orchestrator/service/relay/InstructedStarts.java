package dev.jagt.orchestrator.service.relay;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.service.AgentSessions;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Starts the first session of a task on the instructions it was opened with. */
@Component
@RequiredArgsConstructor
public class InstructedStarts {

  private final AgentSessions sessions;
  private final InstructionWriter writer;

  public void start(String taskId, @Nullable String alias, Path folder, LaunchMode mode) {
    writer.render(taskId);
    sessions.startAgent(taskId, alias, folder, mode);
    writer.told(taskId);
  }
}
