package dev.jagt.orchestrator.service.launch;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.SessionVet;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * The one gate every session start crosses: what holds the start, a credential first, then the
 * memory the machine grants jagt: its limit less what is used, against the size one session is
 * expected to take. A start the gate let pass counts as one session of memory used until it has
 * settled: the use read is that of a session that has not grown yet. A machine that sets no limit,
 * or a configuration that sets no size, never holds a start.
 */
@RequiredArgsConstructor
public class StartGate {

  private static final long BYTES_PER_MB = 1024L * 1024L;
  private static final long SETTLING_MILLIS = Duration.ofMinutes(2).toMillis();

  private final SessionVet credentials;
  private final ConfigService config;
  private final HostMachine host;
  private final Clock clock;
  private final Deque<Long> admitted = new ArrayDeque<>();

  /** Empty lets the start pass and counts it against the next one. */
  public synchronized Optional<String> blocked(Optional<TaskState> task) {
    String failing = task.map(credentials::vet).orElse(null);
    Optional<String> held = failing != null ? Optional.of(failing) : shortage();
    if (held.isEmpty()) {
      admitted.addLast(clock.millis());
    }
    return held;
  }

  /** Why a session due to start waits now, a sentence that stays the same while it does. */
  public synchronized Optional<String> shortage() {
    return Optional.ofNullable(config.load().sessions().sessionMb())
        .filter(megabytes -> missing(megabytes * BYTES_PER_MB))
        .map(megabytes ->
            "waits for memory: one more session needs " + megabytes + " MB of the limit");
  }

  private boolean missing(long expected) {
    HostMachine.Limits limits = host.limits();
    return limits.memoryLimitBytes().isPresent()
        && limits.memoryUsedBytes().isPresent()
        && limits.memoryLimitBytes().get() - limits.memoryUsedBytes().get() - unsettled() * expected
            < expected;
  }

  private long unsettled() {
    long cutoff = clock.millis() - SETTLING_MILLIS;
    while (!admitted.isEmpty() && admitted.getFirst() <= cutoff) {
      admitted.removeFirst();
    }
    return admitted.size();
  }
}
