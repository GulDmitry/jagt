package dev.jagt.orchestrator.eval;

import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The files a session opened with its Read tool, as clone-relative paths, read from its stream-json
 * log.
 */
public record DocsOpened(Set<String> paths) {

  private static final String READ = "Read";

  public static DocsOpened in(String stream, Path clone) {
    JsonMapper mapper = new JsonMapper();
    Set<String> paths = new LinkedHashSet<>();
    for (String line : stream.lines().toList()) {
      if (!line.startsWith("{")) {
        continue;
      }
      for (JsonNode part : mapper.readTree(line).path("message").path("content")) {
        if (READ.equals(part.path("name").asString(""))) {
          Path file = Path.of(part.path("input").path("file_path").asString(""));
          if (file.startsWith(clone)) {
            paths.add(clone.relativize(file).toString());
          }
        }
      }
    }
    return new DocsOpened(paths);
  }
}
