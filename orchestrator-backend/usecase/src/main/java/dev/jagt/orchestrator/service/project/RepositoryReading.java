package dev.jagt.orchestrator.service.project;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.BuildTools;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.project.ProjectSetup.Line;
import dev.jagt.orchestrator.service.project.ProjectSetup.Reading;
import dev.jagt.orchestrator.task.repo.GitRemote;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class RepositoryReading {

  private static final Duration GIT = Duration.ofSeconds(10);
  private static final List<String> DEPLOY_NAMES = List.of("dev", "develop", "staging");

  private final ConfigService configService;
  private final Processes processes;
  private final BuildTools buildTools;
  private final HostMachine host;

  Reading read(String rawPath, @Nullable String own) {
    Path path = ProjectFolders.normalized(host, rawPath);
    String key =
        path.getFileName() == null ? "" : path.getFileName().toString().toLowerCase(Locale.ROOT);
    Optional<String> notRepositoryRoot = problemWith(path);
    if (notRepositoryRoot.isPresent()) {
      return new Reading(
          List.of(new Line(false, notRepositoryRoot.get())), key, "", "", List.of(), List.of());
    }
    List<Line> lines = new ArrayList<>();
    boolean local = keptLocally(path);
    lines.add(
        local
            ? new Line(true, "a git repository with no remote, kept on this machine")
            : remoteLine(path));
    String base = base(path, local);
    lines.add(
        new Line(
            !base.isBlank(),
            base.isBlank()
                ? "no "
                    + (local ? "main or master" : "origin/main or origin/master")
                    + " to cut tasks from"
                : "tasks are cut from " + base));
    List<String> offered = offered(path, base, local);
    String deploy = DEPLOY_NAMES.stream().filter(offered::contains).findFirst().orElse("");
    boolean taken = taken(path, own);
    lines.add(
        new Line(!taken, taken ? "a project already points here" : "no project points here yet"));
    return new Reading(lines, key, base, deploy, offered, buildTools.testCommand(path));
  }

  boolean keptLocally(Path path) {
    Processes.Result remotes = git(path, "remote");
    return remotes.exitCode() == 0 && remotes.stdout().isBlank();
  }

  private Optional<String> problemWith(Path path) {
    if (!Files.isDirectory(path)) {
      return Optional.of("no directory at " + path);
    }
    Processes.Result top = git(path, "rev-parse", "--show-toplevel");
    if (top.exitCode() != 0) {
      boolean notRepository =
          top.exitCode() == 128 && top.stderr().contains("not a git repository");
      return Optional.of(
          notRepository
              ? "not a git repository"
              : "git could not read "
                  + path
                  + ": "
                  + top.stderr().strip().lines().findFirst().orElse(""));
    }
    String toplevel = top.stdout().strip();
    return ConfigWriter.real(Path.of(toplevel)).equals(ConfigWriter.real(path))
        ? Optional.empty()
        : Optional.of("a folder inside the repository at " + toplevel + " — add that instead");
  }

  private Line remoteLine(Path path) {
    Processes.Result remote = git(path, "remote", "get-url", "origin");
    String origin = remote.stdout().strip();
    if (remote.exitCode() == 0 && !origin.isBlank()) {
      return new Line(true, "a git repository, origin " + GitRemote.withoutCredentials(origin));
    }
    if (remote.exitCode() == 0
        || (remote.exitCode() == 2 && remote.stderr().contains("No such remote"))) {
      return new Line(false, "no remote named origin");
    }
    return new Line(
        false,
        "git could not read the remote of "
            + path
            + ": "
            + remote.stderr().strip().lines().findFirst().orElse(""));
  }

  private String base(Path path, boolean local) {
    String prefix = local ? "" : "origin/";
    Optional<String> head =
        local
            ? Optional.empty()
            : gitOut(path, "symbolic-ref", "--short", "refs/remotes/origin/HEAD");
    return head.orElse(
        exists(path, prefix + "main")
            ? prefix + "main"
            : exists(path, prefix + "master") ? prefix + "master" : "");
  }

  private List<String> offered(Path path, String base, boolean local) {
    String prefix = local ? "" : "origin/";
    return gitOut(
            path,
            "for-each-ref",
            "--format=%(refname:short)",
            local ? "refs/heads" : "refs/remotes/origin")
        .stream()
        .flatMap(String::lines)
        .map(String::strip)
        .filter(ref -> !ref.isEmpty() && ref.startsWith(prefix))
        .filter(ref -> !ref.equals(prefix + "HEAD") && !ref.equals(base))
        .map(ref -> ref.substring(prefix.length()))
        .toList();
  }

  private boolean taken(Path path, @Nullable String own) {
    Path real = ConfigWriter.real(path);
    return configService.load().projects().entrySet().stream()
        .filter(project -> !project.getKey().equals(own))
        .anyMatch(project ->
            ConfigWriter.real(ProjectFolders.normalized(host, project.getValue().path()))
                .equals(real));
  }

  private Processes.Result git(Path path, String... args) {
    List<String> command = new ArrayList<>(List.of("git", "-C", path.toString()));
    command.addAll(List.of(args));
    return processes.run(null, GIT, command);
  }

  private Optional<String> gitOut(Path path, String... args) {
    Processes.Result result = git(path, args);
    return result.exitCode() == 0 ? Optional.of(result.stdout().strip()) : Optional.empty();
  }

  private boolean exists(Path path, String ref) {
    return gitOut(path, "rev-parse", "--verify", "--quiet", ref).isPresent();
  }
}
