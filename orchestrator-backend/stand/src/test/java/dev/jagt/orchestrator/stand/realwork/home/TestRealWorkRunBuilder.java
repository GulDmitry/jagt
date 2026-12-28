package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.ServerRun;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import java.time.Clock;
import java.time.Duration;
import java.util.function.Consumer;
import lombok.With;

@With
public record TestRealWorkRunBuilder(
    RealWorkCase work,
    ServerRun server,
    Clock clock,
    Consumer<Duration> pause,
    RunTrack track,
    boolean dry) {

  public static TestRealWorkRunBuilder realWorkRun(
      RealWorkCase work, ServerRun server, Clock clock, Consumer<Duration> pause) {
    return new TestRealWorkRunBuilder(work, server, clock, pause, RunTrack.DESKTOP, false);
  }

  public RealWorkRun build() {
    return new RealWorkRun(
        work, track, dry, (_, _) -> server, clock, pause, Duration.ofMinutes(40));
  }
}
