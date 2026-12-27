package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.port.channel.ChannelKind;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * One delivery at a time per channel: a job waits in its channel's queue and holds no thread until
 * its turn. Channels run side by side; a model channel runs on a thread of its own, never on the
 * pool the others share.
 */
@Component
@Slf4j
public class ChannelLanes {

  private static final long BACKED_UP_SECONDS = 10;

  private final Map<String, ChannelLane> lanes = new ConcurrentHashMap<>();
  private final Executor shared;
  private final Executor model;
  private final ScheduledExecutorService timer;

  public ChannelLanes(
      @Qualifier("notificationDelivery") Executor shared,
      @Qualifier("notificationModelCalls") Executor model,
      @Qualifier("notificationRetries") ScheduledExecutorService timer) {
    this.shared = shared;
    this.model = model;
    this.timer = timer;
  }

  void run(String channel, String kind, Runnable job) {
    ChannelLane lane = lanes.computeIfAbsent(channel, _ -> new ChannelLane(channel));
    lane.queue.add(job);
    lane.start(ChannelKind.MODEL.equals(kind) ? model : shared);
  }

  void runLater(String channel, String kind, long seconds, Runnable job) {
    var _ = timer.schedule(() -> run(channel, kind, job), seconds, TimeUnit.SECONDS);
  }

  private final class ChannelLane {

    private final String channel;
    private final Queue<Runnable> queue = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean running = new AtomicBoolean();

    ChannelLane(String channel) {
      this.channel = channel;
    }

    void start(Executor executor) {
      if (!running.compareAndSet(false, true)) {
        return;
      }
      try {
        executor.execute(() -> drain(executor));
      } catch (RejectedExecutionException _) {
        running.set(false);
        log.atWarn()
            .setMessage("notification lane backed up")
            .addKeyValue("channel", channel)
            .addKeyValue("cause", "channel backed up")
            .addKeyValue("effect", "tried again later")
            .log();
        var _ = timer.schedule(() -> start(executor), BACKED_UP_SECONDS, TimeUnit.SECONDS);
      }
    }

    private void drain(Executor executor) {
      try {
        Runnable job = queue.poll();
        while (job != null) {
          job.run();
          job = queue.poll();
        }
      } finally {
        running.set(false);
        if (!queue.isEmpty()) {
          start(executor);
        }
      }
    }
  }
}
