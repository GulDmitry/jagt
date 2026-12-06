package dev.jagt.orchestrator;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobSource;
import dev.jagt.orchestrator.job.TickScheduler;
import dev.jagt.orchestrator.port.StateEvents;
import dev.jagt.orchestrator.port.terminal.ReadScope;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * What a bean needs from the runtime and cannot make itself: a clock, a client, a pool, a policy.
 */
@Configuration
public class RuntimeWiring {

  private static final int NOTIFY_BACKLOG = 64;
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

  public static Clock utcClock() {
    return Clock.systemUTC();
  }

  @Bean
  public Clock clock() {
    return utcClock();
  }

  @Bean
  public IntConsumer jvmTermination() {
    return System::exit;
  }

  @Bean
  public StateWrittenIsolation applicationEventMulticaster() {
    return new StateWrittenIsolation();
  }

  @Bean
  public StateEvents stateEvents(ApplicationEventPublisher publisher) {
    return publisher::publishEvent;
  }

  @Bean
  @Primary
  public HttpClient httpClient() {
    return HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
  }

  @Bean
  public HttpClient redirectingHttpClient() {
    return HttpClient.newBuilder()
        .connectTimeout(CONNECT_TIMEOUT)
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();
  }

  @Bean
  public RetryPolicy paidRead() {
    return RetryPolicy.PAID_READ;
  }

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
      List<BackgroundJob> jobs, List<JobSource> sources, Clock clock, ReadScope reads) {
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
