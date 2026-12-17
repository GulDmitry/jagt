package dev.jagt.orchestrator.adapter.process;

import dev.jagt.orchestrator.service.Causes;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import lombok.extern.slf4j.Slf4j;

/**
 * Reads a command's stream to its end; a stream closed under it ends the read, keeping what was
 * read.
 */
@Slf4j
public final class OutputDrain implements Runnable {

  private final BufferedReader reader;
  private final Appendable into;

  public OutputDrain(BufferedReader reader, Appendable into) {
    this.reader = reader;
    this.into = into;
  }

  @Override
  public void run() {
    try (reader) {
      Iterator<String> lines = reader.lines().iterator();
      while (lines.hasNext()) {
        into.append(lines.next()).append('\n');
      }
    } catch (IOException | UncheckedIOException e) {
      log.atDebug()
          .setMessage("output drain ended")
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the caller reports the ending")
          .log();
    }
  }
}
