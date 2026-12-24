package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.RoleFiles;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.turn.Step;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The two briefs a Master reader judges by: its own, and the one the session worked to. */
@Component
@RequiredArgsConstructor
@Slf4j
public class MasterBriefs {

  private final OrchestratorPaths paths;
  private final SessionBrief sessionBrief;

  public Optional<String> master(String taskId, ConfigFile.ArbiterConfig config) {
    try {
      return Optional.of(Files.readString(file(config)));
    } catch (IOException unreadable) {
      log.atError()
          .setMessage("master brief unreadable")
          .addKeyValue("task", taskId)
          .addKeyValue("file", config.briefOrDefault())
          .addKeyValue("cause", unreadable.toString())
          .log();
      return Optional.empty();
    }
  }

  /**
   * Where none was named, the first copy that exists, the shipped one last: judging by default asks
   * for no setup.
   */
  public Path file(ConfigFile.ArbiterConfig config) {
    boolean unnamed = config.brief() == null || config.brief().isBlank();
    Path named = paths.root().resolve(config.briefOrDefault());
    return unnamed ? new RoleFiles(paths, "master").briefFile().orElse(named) : named;
  }

  public String author() {
    return sessionBrief.section(Step.CONTEXT).orElse("")
        + sessionBrief.section(Step.SELF_REVIEW).map(review -> "\n\n" + review).orElse("");
  }
}
