package dev.jagt.orchestrator.service.presence;

import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Optional;

/** A window read for a caller whose contract is a throw: a window not read decides nothing. */
public final class WindowFound {

  private WindowFound() {}

  public static <T> Optional<T> of(Reading<T> reading) {
    if (reading instanceof Reading.Read<T>(T value)) {
      return Optional.of(value);
    }
    if (reading instanceof Reading.Gone<T>) {
      return Optional.empty();
    }
    throw new WindowsUnreadable("window " + reading.words());
  }
}
