package dev.jagt.orchestrator;

import dev.jagt.orchestrator.job.JobSource;
import dev.jagt.orchestrator.job.ScheduledJob;
import dev.jagt.orchestrator.job.scheduler.TickScheduler;
import dev.jagt.orchestrator.port.terminal.ReadScope;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
public class ExecutorWiring {

  private static final int NOTIFY_BACKLOG = 64;

  @Bean(destroyMethod = "")
  public Executor notificationDelivery() {
    return new ThreadPoolExecutor(
        0,
        4,
        30,
        TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(NOTIFY_BACKLOG),
        Thread.ofPlatform().name("jagt-notify-", 0).daemon().factory());
  }

  @Bean(destroyMethod = "")
  public Executor notificationModelCalls() {
    SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("jagt-notify-model-");
    executor.setVirtualThreads(true);
    return executor;
  }

  @Bean(destroyMethod = "")
  public ScheduledExecutorService notificationRetries() {
    return Executors.newSingleThreadScheduledExecutor(task -> {
      Thread thread = new Thread(task, "jagt-notify-retry");
      thread.setDaemon(true);
      return thread;
    });
  }

  /** Serial: a sweep runs for minutes, so polls must not pile up behind it. */
  @Bean(destroyMethod = "")
  public Executor autoReviewSweeps() {
    return Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "auto-review");
      thread.setDaemon(true);
      return thread;
    });
  }

  /** Serial: a verify command runs for minutes, so it never runs on the reconcile tick. */
  @Bean(destroyMethod = "")
  public Executor baseRedRechecks() {
    return Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "base-red-recheck");
      thread.setDaemon(true);
      return thread;
    });
  }

  @Bean(destroyMethod = "")
  public ExecutorService boardBroadcaster() {
    return Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "board-sse");
      thread.setDaemon(true);
      return thread;
    });
  }

  /** One thread per job, which holds it for the whole run, and one for the board's heartbeat. */
  @Bean
  public TaskScheduler taskScheduler(
      List<ScheduledJob> jobs, List<JobSource> sources, Clock clock, ReadScope reads) {
    ThreadPoolTaskScheduler scheduler = new TickScheduler(reads);
    scheduler.setPoolSize(
        jobs.size() + sources.stream().mapToInt(source -> source.jobs().size()).sum() + 1);
    scheduler.setClock(clock);
    scheduler.setDaemon(true);
    scheduler.setRemoveOnCancelPolicy(true);
    scheduler.setThreadNamePrefix("scheduling-");
    return scheduler;
  }
}
