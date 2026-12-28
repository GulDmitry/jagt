package dev.jagt.orchestrator.adapter.instance;

import dev.jagt.orchestrator.port.host.layout.Instance;
import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Ends one copy by its pid file and removes its folder; a process that is not that copy's is left
 * alone.
 */
final class CopyStop {

  private static final Duration GRACE = Duration.ofSeconds(40);
  private static final Duration KILLED = Duration.ofSeconds(10);

  void stop(Instance copy, CopyFolder folder) throws IOException {
    Optional<ProcessHandle> running =
        folder.pid().flatMap(ProcessHandle::of).filter(process -> isCopy(process, copy));
    running.ifPresent(this::end);
    folder.remove();
  }

  /** The command line carries the copy's name, so a pid the machine has reused is never ended. */
  private static boolean isCopy(ProcessHandle process, Instance copy) {
    return process
        .info()
        .arguments()
        .map(arguments ->
            Arrays.asList(arguments).contains("--orchestrator.instance=" + copy.name()))
        .orElse(false);
  }

  private void end(ProcessHandle process) {
    process.destroy();
    if (!exitedWithin(process, GRACE)) {
      process.destroyForcibly();
      exitedWithin(process, KILLED);
    }
  }

  private boolean exitedWithin(ProcessHandle process, Duration within) {
    return process.onExit().completeOnTimeout(null, within.toMillis(), TimeUnit.MILLISECONDS).join()
        != null;
  }
}
