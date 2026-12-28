package dev.jagt.orchestrator.service.journal;

import dev.jagt.orchestrator.flow.AppliedMove;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.service.log.RollingFile;
import java.io.IOException;
import java.time.Clock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Every move the task reducer applied, one line each, so a task's trail can be replayed. */
@Service
@Slf4j
public class MoveJournal {

  private final ObjectMapper mapper;
  private final Clock clock;
  private final RollingFile file;

  public MoveJournal(ObjectMapper mapper, Clock clock, RecordPaths records) {
    this.mapper = mapper;
    this.clock = clock;
    this.file = new RollingFile(records.moves());
  }

  /** A move with no time is stamped now; one on a task with no alias is not kept. */
  public void record(AppliedMove applied) {
    if (applied.alias() == null) {
      return;
    }
    long at = applied.at() == 0 ? clock.millis() : applied.at();
    try {
      file.append(
          mapper.writeValueAsString(new AppliedMove(applied.alias(), applied.move(), at)) + "\n");
    } catch (IOException | JacksonException e) {
      log.atWarn()
          .setMessage("move not recorded")
          .addKeyValue("file", file.path())
          .addKeyValue("alias", applied.alias())
          .addKeyValue("cause", e.toString())
          .log();
    }
  }
}
