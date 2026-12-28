package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.ServerRun;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import java.time.Clock;
import java.time.Duration;
import java.util.function.Consumer;
import lombok.With;

@With
public record TestRealWorkRunBuilder(RealWorkCase work, Clock clock, RunTrack track, boolean dry) {

  public static TestRealWorkRunBuilder realWorkRun(RealWorkCase work, Clock clock) {
    return new TestRealWorkRunBuilder(work, clock, RunTrack.DESKTOP, false);
  }

  public RealWorkRun build(ServerRun server, Consumer<Duration> pause) {
    return new RealWorkRun(
        work, track, dry, (_, _) -> server, clock, pause, Duration.ofMinutes(40));
  }
}
