package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.task.observe.Writing;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The tasks that counted as strikes, kept so a restart does not forget them. */
@Component
@RequiredArgsConstructor
@Slf4j
public class ActStrikeRecord {

  private final MarkerPaths markers;

  List<String> kept() {
    try {
      return Files.isRegularFile(markers.actStrikes())
          ? ReadBounds.recordLines(markers.actStrikes())
          : List.of();
    } catch (IOException e) {
      log.atWarn()
          .setMessage("master strikes unread")
          .addKeyValue("file", markers.actStrikes())
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the count starts again")
          .log();
      return List.of();
    }
  }

  void keep(Collection<String> strikes) {
    Writing kept =
        strikes.isEmpty()
            ? forgotten()
            : KeptRecords.write(markers.actStrikes(), String.join("\n", strikes) + "\n");
    if (kept instanceof Writing.Unwritten unwritten) {
      log.atWarn()
          .setMessage("master strikes not kept")
          .addKeyValue("file", markers.actStrikes())
          .addKeyValue("cause", unwritten.cause())
          .addKeyValue("effect", "a restart forgets the count")
          .log();
    }
  }

  private Writing forgotten() {
    try {
      Files.deleteIfExists(markers.actStrikes());
      return new Writing.Written();
    } catch (IOException e) {
      return new Writing.Unwritten(e.toString());
    }
  }
}
