package dev.jagt.orchestrator.service.project;

import dev.jagt.orchestrator.config.ProjectProblems;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.project.setting.ProjectBlocks;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.text.Blank;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * A repository read before it becomes a project, and its entry written into the configuration file
 * the human keeps. The file stays theirs: one block is inserted, changed or deleted under {@code
 * projects:}, every other line is left as it was, and the {@link ConfigWriter} puts back a file
 * that no longer reads afterwards.
 */
@Service
@RequiredArgsConstructor
public class ProjectSetup {

  private static final int LAST_PROJECT = 1;
  private static final Pattern KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_-]{0,39}");

  private final ConfigService configService;
  private final ConfigWriter writer;
  private final RepositoryReading reading;
  private final HostMachine host;

  /**
   * What the path is, and what its entry would most likely say, the project {@code own} not
   * counting as another one pointing at it. Writes nothing.
   */
  public Reading read(String rawPath, @Nullable String own) {
    return reading.read(rawPath, own);
  }

  /**
   * Refuses an entry the file could not hold, and leaves the file as it was when the result does
   * not read.
   */
  public synchronized String add(Entry entry) {
    if (entry.key() == null || !KEY.matcher(entry.key()).matches()) {
      throw new IllegalArgumentException(
          "A key starts with a letter and holds letters, digits, - or _");
    }
    if (configService.load().projects().containsKey(entry.key())) {
      throw new IllegalArgumentException("The key " + entry.key() + " is taken: pick another");
    }
    check(entry);
    return writer.rewrite(
        entry.key(),
        file -> {
          Path path = normalized(entry);
          return ProjectBlocks.inserted(file, entry, path, reading.keptLocally(path));
        },
        "Added " + entry.key() + " to jagt.yml");
  }

  /** What jagt.yml holds for one project, as the edit form starts from it. */
  public Entry entry(String key) {
    ProjectConfig project = configService.load().projects().get(key);
    if (project == null) {
      throw new IllegalArgumentException("No project " + key + " in jagt.yml");
    }
    return new Entry(
        key,
        project.path(),
        project.baseBranch(),
        Blank.toNull(project.deployBranch()),
        project.verifyCommand(),
        project.about(),
        project.labels(),
        project.humanPaths());
  }

  /**
   * Rewrites the managed keys of a project's block, leaving its other keys, comments and every
   * other line.
   */
  public synchronized String edit(Entry entry) {
    if (!configService.load().projects().containsKey(entry.key())) {
      throw new IllegalArgumentException("No project " + entry.key() + " in jagt.yml to change");
    }
    check(entry);
    return writer.rewrite(
        entry.key(),
        file -> ProjectBlocks.replaced(file, entry, normalized(entry)),
        "Changed " + entry.key() + " in jagt.yml");
  }

  /** Deletes a project's block; the last project stays, since jagt does not start without one. */
  public synchronized String remove(String key) {
    Map<String, ProjectConfig> projects = configService.load().projects();
    if (!projects.containsKey(key)) {
      throw new IllegalArgumentException("No project " + key + " in jagt.yml to remove");
    }
    if (projects.size() == LAST_PROJECT) {
      throw new IllegalArgumentException(
          key + " is the only project, and jagt does not start without one");
    }
    return writer.rewrite(
        null, file -> ProjectBlocks.removed(file, key), "Removed " + key + " from jagt.yml");
  }

  private Path normalized(Entry entry) {
    return ProjectFolders.normalized(host, entry.path());
  }

  private void check(Entry entry) {
    Reading reading = read(entry.path(), entry.key());
    if (!reading.ready()) {
      throw new IllegalArgumentException(reading.firstProblem());
    }
    if (entry.baseBranch() == null || entry.baseBranch().isBlank()) {
      throw new IllegalArgumentException("A project names the branch tasks are cut from");
    }
    List<Problem> refused =
        ProjectProblems.of(
            entry.key(),
            new ProjectConfig(
                normalized(entry).toString(),
                entry.baseBranch(),
                entry.deployBranch() == null ? "" : entry.deployBranch(),
                List.of()));
    if (!refused.isEmpty()) {
      throw new IllegalArgumentException(refused.get(0).text());
    }
  }

  public record Line(boolean ok, String text) {}

  public record Reading(
      List<Line> lines,
      String key,
      String baseBranch,
      String deployBranch,
      List<String> deployBranches,
      List<String> verifyCommand) {

    public boolean ready() {
      return lines.stream().allMatch(Line::ok);
    }

    public String firstProblem() {
      return lines.stream()
          .filter(line -> !line.ok())
          .map(Line::text)
          .findFirst()
          .orElse("the path is not ready");
    }
  }

  public record Entry(
      String key,
      String path,
      String baseBranch,
      @Nullable String deployBranch,
      @Nullable List<String> verifyCommand,
      @Nullable String about,
      @Nullable List<String> labels,
      @Nullable List<String> humanPaths) {}
}
