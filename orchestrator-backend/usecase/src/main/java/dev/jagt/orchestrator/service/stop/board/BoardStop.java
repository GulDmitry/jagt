package dev.jagt.orchestrator.service.stop.board;

import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.time.Clock;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * The flag that halts all unattended work; only the human's lift ends it, and a restart keeps it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BoardStop {

  private final MarkerPaths markers;
  private final Clock clock;

  public boolean stopped() {
    return Files.exists(markers.boardStopped());
  }

  public Optional<Standing> standing() {
    try {
      return Optional.of(
          new Standing(Long.parseLong(Files.readString(markers.boardStopped()).strip())));
    } catch (java.nio.file.NoSuchFileException _) {
      return Optional.empty();
    } catch (IOException | NumberFormatException _) {
      return Optional.of(new Standing(0));
    }
  }

  /** True where it was not stopped before. */
  public synchronized boolean engage() {
    if (stopped()) {
      return false;
    }
    try {
      AtomicFiles.write(markers.boardStopped(), Long.toString(clock.millis()));
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot write " + markers.boardStopped(), e);
    }
    log.atWarn()
        .setMessage("board stopped")
        .addKeyValue("effect", "jobs and intake wait for the human's lift")
        .log();
    return true;
  }

  /** True where it stood. */
  public synchronized boolean lift() {
    try {
      boolean was = Files.deleteIfExists(markers.boardStopped());
      log.atInfo().setMessage("board stop lifted").addKeyValue("previous", was).log();
      return was;
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot remove " + markers.boardStopped(), e);
    }
  }

  /** {@code at} is epoch millis. */
  public record Standing(long at) {}
}
