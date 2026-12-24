package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.refine.change.Replay;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SettingsYaml;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * What {@code roles/refine/refine.yml} over its {@code .dist} says, read on every call. The role is
 * off unless {@code jagt.yml} turns it on; a value that cannot be read leaves its default.
 */
@Component
@RequiredArgsConstructor
public class RefineSettings {

  public static final String ROLE = "refine";

  private final ConfigService configService;
  private final OrchestratorPaths paths;

  public Settings load() {
    Settings read = Settings.defaults(configService.load().role(ROLE).enabledOrDefault());
    Path folder = paths.root().resolve("roles").resolve(ROLE);
    for (String name : List.of("refine.yml.dist", "refine.yml")) {
      Path file = folder.resolve(name);
      if (Files.isRegularFile(file)) {
        read = layered(read, file);
      }
    }
    return read;
  }

  private static Settings layered(Settings below, Path file) {
    return SettingsYaml.read(file).map(document -> layered(below, document)).orElse(below);
  }

  private static Settings layered(Settings below, Map<?, ?> document) {
    Map<?, ?> schedule = section(document, "schedule");
    Map<?, ?> threshold = section(document, "threshold");
    return new Settings(
        below.enabled(),
        document.get("project") instanceof String name ? name.strip() : below.project(),
        positive(schedule.get("intervalHours"), below.intervalHours()),
        new Threshold(
            positive(threshold.get("requests"), below.threshold().requests()),
            positive(threshold.get("days"), below.threshold().days())),
        positive(document.get("maxProposalsPerRun"), below.maxProposals()),
        positive(document.get("unmatchedDays"), below.unmatchedDays()),
        homes(document.get("homes"), below.homes()),
        replay(section(document, "replay"), below.replay()));
  }

  private static Map<?, ?> section(Map<?, ?> document, String key) {
    return document.get(key) instanceof Map<?, ?> named ? named : Map.of();
  }

  private static int positive(@Nullable Object written, int standing) {
    return written instanceof Integer value && value > 0 ? value : standing;
  }

  private static Replay replay(Map<?, ?> written, Replay standing) {
    List<String> command =
        written.get("command") instanceof List<?> list
            ? list.stream().filter(String.class::isInstance).map(String.class::cast).toList()
            : standing.command();
    return new Replay(command, positive(written.get("timeoutMinutes"), standing.timeoutMinutes()));
  }

  private static Map<String, List<String>> homes(
      @Nullable Object written, Map<String, List<String>> standing) {
    if (!(written instanceof Map<?, ?> named)) {
      return standing;
    }
    Map<String, List<String>> homes = new LinkedHashMap<>();
    named.forEach((kind, paths) -> {
      if (kind instanceof String key && paths instanceof List<?> list) {
        homes.put(
            key, list.stream().filter(String.class::isInstance).map(String.class::cast).toList());
      }
    });
    return homes;
  }

  /**
   * An empty {@code project} proposes nothing; a kind with no {@code homes} row gets no proposal.
   * {@code replay} proves a change on a past commit; with no command no change is proposed as code.
   */
  public record Settings(
      boolean enabled,
      String project,
      int intervalHours,
      Threshold threshold,
      int maxProposals,
      int unmatchedDays,
      Map<String, List<String>> homes,
      Replay replay) {

    public static Settings defaults(boolean enabled) {
      return new Settings(
          enabled, "", 24, new Threshold(3, 30), 3, 180, Map.of(), new Replay(List.of(), 30));
    }
  }

  /** A class is a cluster past {@code requests} different tasks inside {@code days}. */
  public record Threshold(int requests, int days) {}
}
