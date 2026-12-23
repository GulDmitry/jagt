package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder;
import dev.jagt.orchestrator.service.journal.StopLog;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.stop.StopAnnouncements;
import dev.jagt.orchestrator.service.stop.StopPolicy;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.Executor;
import lombok.With;
import tools.jackson.databind.json.JsonMapper;

@With
public record TestAutoReviewSchedulerBuilder(Path root) {

  public static TestAutoReviewSchedulerBuilder autoReviewScheduler() {
    return new TestAutoReviewSchedulerBuilder(Path.of("/state"));
  }

  public ConfigFile enabledConfig() {
    return ConfigFile.defaults()
        .withAutoReview(ConfigFile.AutoReviewConfig.defaults().withEnabled(true));
  }

  public SweepResult pendingSweep() {
    return new SweepResult(SweepResult.Kind.PENDING, "pending");
  }

  public TaskState dueTask(long now) {
    return pollingTask()
        .withMrCreatedAt(now - Duration.ofMinutes(30).toMillis())
        .withLastPolledAt(now - Duration.ofMinutes(30).toMillis())
        .build();
  }

  public TaskState windowElapsedTask(long now) {
    return pollingTask().withMrCreatedAt(now - Duration.ofHours(25).toMillis()).build();
  }

  public TaskState closedOtherTask(long now) {
    return pollingTask()
        .withStatus(TaskStatus.DONE)
        .withMrUrl("http://mr/2")
        .withMrCreatedAt(now - Duration.ofMinutes(30).toMillis())
        .build();
  }

  public AutoReviewScheduler build(StateService state, ReviewSweepService sweep) {
    return build(state, new TestFixedConfigServiceBuilder(enabledConfig()).build(), sweep);
  }

  public AutoReviewScheduler build(
      StateService state, ReviewSweepService sweep, Executor executor, Clock clock) {
    return build(
        state,
        new TestFixedConfigServiceBuilder(enabledConfig()).build(),
        sweep,
        executor,
        clock,
        new FakeJobFaults());
  }

  public AutoReviewScheduler build(
      StateService state, ConfigService config, ReviewSweepService sweep) {
    return build(state, config, sweep, Runnable::run, new FakeClock(), new FakeJobFaults());
  }

  public AutoReviewScheduler build(
      StateService state,
      ConfigService config,
      ReviewSweepService sweep,
      Executor executor,
      Clock clock,
      FakeJobFaults faults) {
    RecordPaths paths = new RecordPaths(new Layout(root, root.resolve("state.json")));
    return new AutoReviewScheduler(
        state,
        config,
        new AutoReviewPolls(
            sweep,
            new TaskStops(
                new StopPolicy(
                    _ -> Arbiter.Profile.OFF,
                    ConfigFile.defaults()::loopBreakerOrDefault,
                    new StopAnnouncements(new StopLog(new JsonMapper(), paths))),
                state,
                Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC),
                new FlowRules(new TaskChart(Composition.builtIn()))),
            executor,
            state,
            faults),
        clock);
  }
}
