package dev.jagt.orchestrator.service.launch;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.SessionVet;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * The one gate every session start crosses: what holds the start, a credential first, then the
 * memory the machine grants jagt: its limit less what is used, against the size one session is
 * expected to take. A machine that sets no limit, or a configuration that sets no size, never holds
 * a start.
 */
@RequiredArgsConstructor
public class StartGate {

  private static final long BYTES_PER_MB = 1024L * 1024L;

  private final SessionVet credentials;
  private final ConfigService config;
  private final HostMachine host;

  public Optional<String> blocked(Optional<TaskState> task) {
    String failing = task.map(credentials::vet).orElse(null);
    return failing != null ? Optional.of(failing) : shortage();
  }

  /** Why a session due to start waits now, a sentence that stays the same while it does. */
  public Optional<String> shortage() {
    return Optional.ofNullable(config.load().sessions().sessionMb())
        .filter(megabytes -> missing(megabytes * BYTES_PER_MB))
        .map(megabytes ->
            "waits for memory: one more session needs " + megabytes + " MB of the limit");
  }

  private boolean missing(long expected) {
    HostMachine.Limits limits = host.limits();
    return limits.memoryLimitBytes().isPresent()
        && limits.memoryUsedBytes().isPresent()
        && limits.memoryLimitBytes().get() - limits.memoryUsedBytes().get() < expected;
  }
}
