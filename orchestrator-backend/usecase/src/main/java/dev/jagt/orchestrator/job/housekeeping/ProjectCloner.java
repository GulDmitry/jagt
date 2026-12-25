package dev.jagt.orchestrator.job.housekeeping;

import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.OneLine;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;

/** Clones one url into a folder; a clone that fails leaves no partial folder and says why. */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectCloner {

  private static final Duration CLONE_TIMEOUT = Duration.ofMinutes(30);

  private final Processes processes;
  private final JobFaults faults;

  /** The cause the clone failed with, booked against the running job; {@code null} if it worked. */
  @Nullable String clone(String url, Path folder) {
    String cause = failure(url, folder);
    if (cause != null) {
      faults.faulted(cause);
      discard(folder);
    }
    return cause;
  }

  private @Nullable String failure(String url, Path folder) {
    try {
      Files.createDirectories(folder.getParent());
      Processes.Result result =
          processes.run(
              folder.getParent(),
              CLONE_TIMEOUT,
              Map.of("GIT_TERMINAL_PROMPT", "0"),
              List.of("git", "clone", url, folder.toString()));
      if (result.exitCode() == 0) {
        return null;
      }
      String said = OneLine.clipped(result.stderr().isBlank() ? result.stdout() : result.stderr());
      return said == null || said.isBlank() ? "git clone exit " + result.exitCode() : said;
    } catch (IOException | Processes.CommandFailed failed) {
      return Causes.of(failed);
    }
  }

  private static void discard(Path folder) {
    try {
      FileSystemUtils.deleteRecursively(folder);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("partial clone kept")
          .addKeyValue("path", folder)
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the next run cannot clone there")
          .log();
    }
  }
}
