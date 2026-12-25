package dev.jagt.orchestrator.job.fault;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.round.RoundReading;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

final class FaultTicksModel {

  private final FaultSceneModel scene;
  private final FaultServicesModel services;
  private final FaultPortsModel ports;
  private final Duration tick;

  FaultTicksModel(
      FaultSceneModel scene, FaultServicesModel services, FaultPortsModel ports, Duration tick) {
    this.scene = scene;
    this.services = services;
    this.ports = ports;
    this.tick = tick;
    doAnswer(_ -> swept()).when(ports.getCapabilities().getSweep()).sweep(anyString());
  }

  void polled() {
    job("autoreview", services.current().jobs().polled().autoReview()::run);
  }

  void movedOn() {
    job("your-move", services.current().jobs().polled().yourMove()::run);
  }

  void ticked() {
    scene.clock().advance(tick);
    Stream.generate(ports.getRetries()::poll)
        .limit(ports.getRetries().size())
        .forEach(Runnable::run);
    FaultStackModel stack = services.current();
    FaultStackModel.Jobs jobs = stack.jobs();
    job("auto-review", this::swept);
    job(jobs.watchdog().id(), jobs.watchdog()::run);
    job(jobs.reconcile().id(), () -> jobs.reconcile().runOn(stack.state().tasks()));
    job(jobs.deploy().id(), () -> jobs.deploy().runOn(stack.state().tasks()));
    job(jobs.close().id(), jobs.close()::run);
    job(jobs.outward().trackerPosts().id(), jobs.outward().trackerPosts()::run);
    job(jobs.points().id(), jobs.points()::run);
    job(jobs.outward().custom().id(), jobs.outward().custom()::run);
    job(services.refine().id(), services.refine()::run);
  }

  void hostRead() {
    job("auto-review", this::swept);
  }

  void late() {
    job("auto-review", () -> scene.checks().holdLate(read()));
  }

  // a job is a plug-in: a failure it throws is traced as one the schedule never caused
  private void job(String id, Runnable run) {
    FaultTraceModel trace = scene.trace();
    try {
      run.run();
    } catch (WindowsUnreadable _) {
      trace.add(trace.stamp(id) + " read no windows");
    } catch (AssistantUnavailable _) {
      trace.add(trace.stamp(id) + " read no assistant");
    } catch (IllegalStateException | IllegalArgumentException | UncheckedIOException e) {
      trace.add(trace.stamp(id) + " failed: " + e);
      trace.fail(id + " threw " + e + ", which no fault of the schedule threw");
    }
  }

  private SweepResult swept() {
    FaultReadModel read = scene.checks().takeLate().orElseGet(this::read);
    FaultTraceModel trace = scene.trace();
    if (read.facts().facts().isEmpty()) {
      trace.add(trace.stamp("auto-review") + " unread: " + read.facts().failure());
      return new SweepResult(SweepResult.Kind.UNREADABLE, "unread");
    }
    SweepResult result =
        services
            .current()
            .outcome()
            .settle(
                new RoundReading.Round(
                    new TaskProject(scene.task().id(), scene.task().project()),
                    scene.task().request(),
                    read.facts().facts().get(),
                    new RoundIds.Read(List.of(), Optional.of(new HostId(read.tip())), List.of()),
                    read.tip(),
                    read.at()));
    trace.add(trace.stamp("auto-review") + " " + result.kind());
    return result;
  }

  private FaultReadModel read() {
    FaultStackModel stack = services.current();
    Generation at =
        Generation.of(Generation.Kind.HEAD, stack.state().task(scene.task().id()).orElseThrow());
    return new FaultReadModel(
        stack
            .round()
            .read(
                new TaskProject(scene.task().id(), scene.task().project()), scene.task().request()),
        scene.deploy().tip(),
        at);
  }
}
