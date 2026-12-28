package dev.jagt.orchestrator.config.declared;

import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** The MCP server names a pinned declaration holds, written inline as JSON or as a file's path. */
@Slf4j
public final class DeclaredServers {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private DeclaredServers() {}

  public static Reading<List<String>> of(String pinned) {
    try {
      String json = pinned.strip().startsWith("{") ? pinned : Files.readString(Path.of(pinned));
      return new Reading.Read<>(
          List.copyOf(JSON.readTree(json).path("mcpServers").propertyNames()));
    } catch (IOException | InvalidPathException | JacksonException e) {
      log.atDebug()
          .setMessage("declared servers unreadable")
          .addKeyValue("path", pinned)
          .addKeyValue("cause", e.toString())
          .log();
      return new Reading.Unreadable<>(Observation.Cause.UNPARSED, e.toString());
    }
  }
}
