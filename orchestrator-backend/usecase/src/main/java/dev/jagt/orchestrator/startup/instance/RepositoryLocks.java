package dev.jagt.orchestrator.startup.instance;

import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.layout.Instance;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * One lock file per repository a project names by path, in the folder its checkouts share: the
 * instance and process holding it. A branch or worktree one instance registers there is seen by
 * every other, so only one live instance works on a repository. A dead holder's lock is reclaimed.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RepositoryLocks {

  static final String FILE = "jagt-instance.lock";

  private static final Pattern LINE = Pattern.compile("(\\S+) (\\d{1,18})");

  private final ConfigService configService;
  private final Instance instance;
  private final Processes processes;

  /** A problem for each repository whose lock another live process holds. */
  List<Problem> problems() {
    List<Problem> held = new ArrayList<>();
    for (Path lock : locks()) {
      holder(lock)
          .filter(this::otherAndAlive)
          .ifPresent(who ->
              held.add(
                  new Problem(
                      "orchestrator.projects",
                      "A project's repository is held by "
                          + who.text()
                          + " through "
                          + lock
                          + ": stop that instance, or name another repository.")));
    }
    return held;
  }

  void take() {
    for (Path lock : locks()) {
      if (holder(lock).filter(this::otherAndAlive).isPresent()) {
        continue;
      }
      write(lock);
    }
  }

  void release() {
    for (Path lock : locks()) {
      holder(lock).filter(Holder::isThisProcess).ifPresent(_ -> delete(lock));
    }
  }

  private List<Path> locks() {
    List<Path> locks = new ArrayList<>();
    for (ProjectConfig project : byPath()) {
      try {
        GitCommonDir.of(Path.of(project.path()))
            .map(common -> common.resolve(FILE))
            .filter(lock -> !locks.contains(lock))
            .ifPresent(locks::add);
      } catch (IOException e) {
        log.atWarn()
            .setMessage("repository folder not read")
            .addKeyValue("path", project.path())
            .addKeyValue("cause", e.toString())
            .addKeyValue("effect", "another instance may work on this repository")
            .log();
      }
    }
    return locks;
  }

  private List<ProjectConfig> byPath() {
    try {
      return configService.load().projects().values().stream()
          .filter(project -> !project.hasUrl() && !project.path().isBlank())
          .toList();
    } catch (ConfigSource.Unreadable e) {
      log.atWarn()
          .setMessage("projects not read")
          .addKeyValue("source", "jagt.yml")
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "another instance may work on this repository")
          .log();
      return List.of();
    }
  }

  private boolean otherAndAlive(Holder holder) {
    return !holder.isThisProcess() && !(processes.process(holder.pid()) instanceof Reading.Gone<?>);
  }

  private Optional<Holder> holder(Path lock) {
    if (!Files.isRegularFile(lock)) {
      return Optional.empty();
    }
    try {
      Matcher line = LINE.matcher(Files.readString(lock).strip());
      return line.matches()
          ? Optional.of(new Holder(line.group(1), Long.parseLong(line.group(2))))
          : Optional.empty();
    } catch (IOException e) {
      log.atWarn()
          .setMessage("repository lock not read")
          .addKeyValue("path", lock)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "another instance may work on this repository")
          .log();
      return Optional.empty();
    }
  }

  private void write(Path lock) {
    if (KeptRecords.write(lock, instance.name() + " " + ProcessHandle.current().pid() + "\n")
        instanceof Writing.Unwritten(String cause)) {
      log.atWarn()
          .setMessage("repository lock not written")
          .addKeyValue("path", lock)
          .addKeyValue("cause", cause)
          .addKeyValue("effect", "another instance may work on this repository")
          .log();
    }
  }

  private void delete(Path lock) {
    try {
      Files.deleteIfExists(lock);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("repository lock not removed")
          .addKeyValue("path", lock)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "another instance may work on this repository")
          .log();
    }
  }

  private record Holder(String instance, long pid) {

    boolean isThisProcess() {
      return pid == ProcessHandle.current().pid();
    }

    String text() {
      return "instance '" + instance + "' (process " + pid + ")";
    }
  }
}
