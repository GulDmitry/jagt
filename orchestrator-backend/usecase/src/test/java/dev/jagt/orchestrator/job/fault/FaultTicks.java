package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import java.time.Duration;
import java.util.stream.Stream;

final class FaultTicks {

  private final FaultScene scene;
  private final FaultServices services;
  private final FaultPorts ports;
  private final Duration tick;

  FaultTicks(FaultScene scene, FaultServices services, FaultPorts ports, Duration tick) {
    this.scene = scene;
    this.services = services;
    this.ports = ports;
    this.tick = tick;
  }

  void ticked() {
    scene.clock().advance(tick);
    Stream.generate(ports.getRetries()::poll)
        .limit(ports.getRetries().size())
        .forEach(Runnable::run);
    FaultStack stack = services.current();
    FaultStack.Jobs jobs = stack.jobs();
    job("auto-review", this::swept);
    job(jobs.watchdog().id(), jobs.watchdog()::run);
    job(jobs.reconcile().id(), () -> jobs.reconcile().runOn(stack.state().tasks()));
    job(jobs.deploy().id(), () -> jobs.deploy().runOn(stack.state().tasks()));
    job(jobs.close().id(), jobs.close()::run);
    job(jobs.points().id(), jobs.points()::run);
  }

  void late() {
    job("auto-review", () -> scene.checks().holdLate(read()));
  }

  // a job is a plug-in: whatever it throws is traced as a failure the schedule never caused
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private void job(String id, Runnable run) {
    FaultTrace trace = scene.trace();
    try {
      run.run();
    } catch (WindowsUnreadable _) {
      trace.add(trace.stamp(id) + " read no windows");
    } catch (AssistantUnavailable _) {
      trace.add(trace.stamp(id) + " read no assistant");
    } catch (RuntimeException e) {
      trace.add(trace.stamp(id) + " failed: " + e);
      trace.fail(id + " threw " + e + ", which no fault of the schedule threw");
    }
  }

  private void swept() {
    FaultRead read = scene.checks().takeLate().orElseGet(this::read);
    FaultTrace trace = scene.trace();
    if (read.facts().facts().isEmpty()) {
      trace.add(trace.stamp("auto-review") + " unread: " + read.facts().failure());
      return;
    }
    SweepResult result =
        services
            .current()
            .outcome()
            .settle(
                scene.task().id(),
                scene.task().project(),
                scene.task().request(),
                read.facts().facts().get(),
                read.tip(),
                read.at());
    trace.add(trace.stamp("auto-review") + " " + result.kind());
  }

  private FaultRead read() {
    FaultStack stack = services.current();
    Generation at =
        Generation.of(Generation.Kind.HEAD, stack.state().task(scene.task().id()).orElseThrow());
    return new FaultRead(
        stack.round().read(scene.task().id(), scene.task().project(), scene.task().request()),
        scene.deploy().tip(),
        at);
  }
}
