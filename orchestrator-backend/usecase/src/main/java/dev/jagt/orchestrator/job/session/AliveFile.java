package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.service.presence.DowntimeRecord;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** The alive stamp file and the downtimes file beside it. */
@Service
@Slf4j
public class AliveFile {

  private final Path stamp;
  private final Path downtimes;

  public AliveFile(MarkerPaths markers) {
    stamp = markers.alive();
    downtimes = markers.beside(DowntimeRecord.FILE);
  }

  /** Epoch millis of the last stamp; 0 where none was left or it could not be read. */
  long read() {
    if (!Files.isRegularFile(stamp)) {
      return 0;
    }
    try {
      return Instant.parse(Files.readString(stamp).strip()).toEpochMilli();
    } catch (IOException | DateTimeParseException e) {
      log.atWarn()
          .setMessage("alive stamp unread")
          .addKeyValue("path", stamp)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "this start reads no last alive stamp")
          .log();
      return 0;
    }
  }

  void stamp(Instant now) {
    KeptRecords.write(stamp, now.toString()).orThrow("cannot write " + stamp);
  }

  void appendDowntime(long from, long to) {
    KeptRecords.append(downtimes, from + " " + to + "\n").orThrow("cannot append to " + downtimes);
  }
}
