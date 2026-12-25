package dev.jagt.orchestrator.config.role.brief;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.RoleFiles;
import dev.jagt.orchestrator.task.turn.Turn;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The briefs under {@code roles/}: which version of each is in force, and which a human edited. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RoleBriefs {

  private static final int DIGEST_CHARS = 12;

  private final OrchestratorPaths paths;

  /** The digest of the brief in force, by role id; a role without a brief is left out. */
  public Map<String, String> digests() {
    Map<String, String> digests = new TreeMap<>();
    for (String id : ids()) {
      digestOf(id).ifPresent(digest -> digests.put(id, digest));
    }
    return digests;
  }

  /** The human's brief files that differ from the shipped ones, relative to the root. */
  public List<String> edited() {
    return ids().stream().flatMap(id -> new RoleFiles(paths, id).editedBrief().stream()).toList();
  }

  private Optional<String> digestOf(String id) {
    String brief = new RoleFiles(paths, id).text();
    return brief.isEmpty()
        ? Optional.empty()
        : Optional.of(Turn.digestOf(brief).substring(0, DIGEST_CHARS));
  }

  private List<String> ids() {
    Path roles = paths.root().resolve("roles");
    if (!Files.isDirectory(roles)) {
      return List.of();
    }
    try (Stream<Path> folders = Files.list(roles)) {
      return folders.map(folder -> folder.getFileName().toString()).sorted().toList();
    } catch (IOException unread) {
      log.atWarn()
          .setMessage("role folders unreadable")
          .addKeyValue("file", roles)
          .addKeyValue("cause", unread.toString())
          .log();
      return List.of();
    }
  }
}
