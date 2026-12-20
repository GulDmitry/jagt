package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Git reads whose output is held only up to a bound, so a vast change cannot fill memory. */
@Component
@RequiredArgsConstructor
public class BoundedGit {

  private final Processes processRunner;

  Processes.Result run(Path workingDir, int maxStdoutChars, List<String> command) {
    return processRunner.runBounded(workingDir, GitCommands.GIT_TIMEOUT, maxStdoutChars, command);
  }
}
