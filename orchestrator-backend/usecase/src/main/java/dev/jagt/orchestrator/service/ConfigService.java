package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.config.source.keys.RenamedKeys;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.stop.ActHalt;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.review.LoopBreaker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads {@code jagt.yml} on every access, so edits are picked up without restarting — which is why
 * this parses the file itself instead of taking Spring's binding of it, that one happening once at
 * startup. A whole section may be omitted: {@link ConfigFile}'s accessors coalesce a missing one to
 * its all-default instance.
 */
@Service
@RequiredArgsConstructor
public class ConfigService implements LoopBreaker.Current {

  private final JsonMapper mapper = new JsonMapper();
  private final ConfigSource source;
  private final AgentTranscript agentRuntime;
  private final ActHalt actStops;
  private final Checkers checkers;
  private final KeptNumbers kept;

  public boolean fileExists() {
    return source.fileExists();
  }

  public boolean anyCheckerEnabled() {
    return load().anyCheckerEnabled(checkers.withJobs());
  }

  /** The file as written, a number outside its range included: what the start check judges. */
  public ConfigFile loadAsWritten() {
    return read(source.section());
  }

  public ConfigFile load() {
    Object section = source.section();
    if (section == null) {
      return read(null);
    }
    ConfigFile written = read(section);
    return kept.of(section, written).map(this::read).orElse(written);
  }

  private ConfigFile read(@Nullable Object section) {
    ConfigFile config = ConfigFile.defaults();
    if (section != null) {
      try {
        ConfigFile parsed = mapper.convertValue(WrittenConfig.layered(section), ConfigFile.class);
        config =
            parsed.projects() == null
                ? parsed.withProjects(Map.of())
                : WrittenConfig.withClonePaths(parsed, source::clone);
      } catch (JacksonException | IllegalArgumentException malformed) {
        throw new ConfigSource.Unreadable(
            "jagt.yml does not fit: "
                + malformed.getMessage()
                + ", sections "
                + WrittenConfig.keys(section),
            malformed);
      }
    }
    return WrittenConfig.arbiterByDefault(
        config, agentRuntime.readsWhatTheHumanTyped(), actStops.halted());
  }

  @Override
  public LoopBreaker current() {
    return load().loopBreakerOrDefault();
  }

  /**
   * The names the human wrote under {@code orchestrator}, INCLUDING ones nothing binds — both
   * readers drop those.
   */
  public Set<String> declaredKeys(String... under) {
    @Nullable Object section = source.section();
    for (String key : under) {
      section = WrittenConfig.child(section, key);
    }
    return WrittenConfig.keys(section);
  }

  /** The renamed keys the file still writes under their old name. */
  public List<RenamedKeys.Rename> renamedKeysWritten() {
    return RenamedKeys.written(source.section());
  }

  /**
   * Full dotted paths of written keys no config record reads: what a read-back of the parsed config
   * no longer holds. A written null is no value, so it never counts.
   */
  public List<String> unreadKeys() {
    if (!(source.section() instanceof Map<?, ?>)) {
      return List.of();
    }
    Object layered = WrittenConfig.layered(source.section());
    List<String> unread = new ArrayList<>();
    WrittenConfig.collectUnread(
        "orchestrator",
        mapper.valueToTree(layered),
        mapper.valueToTree(mapper.convertValue(layered, ConfigFile.class)),
        unread);
    return unread;
  }

  public ProjectConfig project(String projectKey) {
    Map<String, ProjectConfig> projects = load().projects();
    ProjectConfig project = projects.get(projectKey);
    if (project == null) {
      throw new IllegalArgumentException(
          "Unknown project '" + projectKey + "'. Known projects: " + projects.keySet());
    }
    return project;
  }
}
