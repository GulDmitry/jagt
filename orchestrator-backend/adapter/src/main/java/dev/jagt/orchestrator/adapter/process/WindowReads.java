package dev.jagt.orchestrator.adapter.process;

import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;

/** A window read as a {@link Reading}: a value, nothing there, or a read that failed. */
@Slf4j
public final class WindowReads {

  private WindowReads() {}

  public static <T> Reading<T> of(String method, Supplier<Optional<T>> window) {
    try {
      return window.get().<Reading<T>>map(Reading.Read::new).orElseGet(Reading.Gone::new);
    } catch (IllegalStateException failed) {
      String cause = Causes.of(failed);
      log.atWarn()
          .setMessage("window read failed")
          .addKeyValue("method", method)
          .addKeyValue("cause", cause)
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED, cause);
    }
  }
}
