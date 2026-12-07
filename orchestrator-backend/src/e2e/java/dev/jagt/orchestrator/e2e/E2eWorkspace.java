package dev.jagt.orchestrator.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.awaitility.Awaitility.await;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.job.JobScheduler;
import dev.jagt.orchestrator.service.git.TaskBranches;
import dev.jagt.orchestrator.task.repo.GitRemote;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

final class E2eWorkspace {

  private static final Duration WAIT_CEILING = Duration.ofMinutes(5);

  private static final String TMUX_PREFIX = "jagt-e2e-";
  static final String TMUX_SESSION = TMUX_PREFIX + ProcessHandle.current().pid();

  private E2eWorkspace() {}

  static void awaitFullRunStartedAfterNow(JobScheduler jobs, String job) {
    long since = System.currentTimeMillis();
    await()
        .atMost(WAIT_CEILING)
        .pollInterval(Duration.ofMillis(100))
        .until(() -> {
          try {
            jobs.runNow(job);
            return true;
          } catch (IllegalStateException _) {
            return false;
          }
        });
    await()
        .atMost(WAIT_CEILING)
        .pollInterval(Duration.ofMillis(100))
        .until(() ->
            jobs.statuses(since).stream()
                .filter(status -> status.id().equals(job))
                .anyMatch(status ->
                    !status.running()
                        && status.lastStartedAt() != null
                        && status.lastStartedAt() >= since));
  }

  static void createRepositoryWithOrigin(Path origin, Path repo)
      throws IOException, InterruptedException {
    Files.createDirectories(origin);
    Files.createDirectories(repo);
    git(origin, "init", "--bare", "--initial-branch=main", ".");
    git(repo, "init", "--initial-branch=main", ".");
    git(repo, "config", "user.email", "e2e@example.com");
    git(repo, "config", "user.name", "jagt e2e");
    Files.writeString(repo.resolve("README.md"), "e2e fixture\n");
    git(repo, "add", "README.md");
    git(repo, "commit", "-m", "Initial commit");
    git(repo, "remote", "add", "origin", remoteUrl(origin));
    git(repo, "push", "-u", "origin", "main");
    git(repo, "push", "origin", "main:refs/heads/dev");
  }

  static String remoteUrl(Path origin) {
    return "file://" + origin;
  }

  static String requestUrl(Path origin) {
    return "https://code.example/"
        + GitRemote.projectPath(remoteUrl(origin))
        + "/-/merge_requests/1";
  }

  static void createRootMarker(Path root) throws IOException {
    Files.createDirectories(root);
    Files.writeString(root.resolve("mcp_client.js"), "// e2e placeholder proxy\n");
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../roles/session/brief.md.dist"),
        root.resolve("roles/session/brief.md.dist"),
        StandardCopyOption.REPLACE_EXISTING);
    Files.copy(
        Path.of("../roles/session/cases.md.dist"),
        root.resolve("roles/session/cases.md.dist"),
        StandardCopyOption.REPLACE_EXISTING);
    Files.createDirectories(root.resolve("roles/master"));
    Files.copy(
        Path.of("../roles/master/cases.md.dist"),
        root.resolve("roles/master/cases.md.dist"),
        StandardCopyOption.REPLACE_EXISTING);
    Files.createDirectories(root.resolve("roles/acceptance"));
    Files.copy(
        Path.of("../roles/acceptance/role.yml.dist"),
        root.resolve("roles/acceptance/role.yml.dist"),
        StandardCopyOption.REPLACE_EXISTING);
  }

  static void writeConfig(Path configFile, Path projectPath, TaskFlowCase flowCase)
      throws IOException {
    writeConfig(configFile, projectPath, flowCase.viewMode(), flowCase.autoReview());
    Files.writeString(configFile, "  master: { mode: \"off\" }\n", StandardOpenOption.APPEND);
  }

  static void writeConfig(Path configFile, Path projectPath, String viewMode, boolean autoReview)
      throws IOException {
    writeConfig(configFile, new LinkedHashMap<>(Map.of("proj", projectPath)), viewMode, autoReview);
  }

  static void writeConfig(Path configFile, Path projectPath, MasterModeCase master)
      throws IOException {
    writeConfig(configFile, new LinkedHashMap<>(Map.of("proj", projectPath)), "shared", false);
    Files.writeString(
        configFile,
        """
          master: { mode: "%s", mine: [%s] }
        """
            .formatted(master.mode(), String.join(", ", master.mine())),
        StandardOpenOption.APPEND);
  }

  static void writeConfig(
      Path configFile, Map<String, Path> projects, String viewMode, boolean autoReview)
      throws IOException {
    Files.createDirectories(configFile.getParent());
    String configured =
        projects.entrySet().stream()
            .map(project ->
                """
                %s: { path: "%s", baseBranch: origin/main, deployBranch: dev }\
                """
                    .formatted(project.getKey(), project.getValue()))
            .collect(Collectors.joining("\n    "));
    Files.writeString(
        configFile,
        """
        orchestrator:
          projects:
            %s
          viewer: { session: "%s", viewMode: "%s" }
          autoReview: { enabled: %s }
          roles:
            code-reviewer: { enabled: false }
          notifications:
            channels: { desktop: { kind: desktop } }
            points:
              conflict-stalled: [ { channel: desktop, title: "deploy conflict stalled", text: "{next}" } ]
        """
            .formatted(configured, TMUX_SESSION, viewMode, autoReview));
  }

  static void failVerificationWith(Path configFile, String shellScript) throws IOException {
    String configured = Files.readString(configFile);
    Files.writeString(
        configFile,
        configured.replace(
            "deployBranch: dev }",
            "deployBranch: dev, verifyCommand: [\"sh\", \"-c\", \"" + shellScript + "\"] }"));
  }

  static void stopRoundsOfOneStepAfter(Path configFile, int rounds) throws IOException {
    Files.writeString(
        configFile, "  loopBreaker: { rounds: " + rounds + " }\n", StandardOpenOption.APPEND);
  }

  static void stallConflictsAfterMinutes(Path configFile, int minutes) throws IOException {
    Files.writeString(
        configFile, "  conflictStallMinutes: " + minutes + "\n", StandardOpenOption.APPEND);
  }

  static void resetDeployBranch(Path repo) {
    gitQuietly(repo, "push", "--force", "origin", "origin/main:refs/heads/dev");
  }

  static void commitOnDeployBranch(Path repo, String file, String content)
      throws IOException, InterruptedException {
    git(repo, "fetch", "origin");
    git(repo, "checkout", "-B", "e2e-deploy-side", "origin/dev");
    Files.writeString(repo.resolve(file), content);
    git(repo, "add", file);
    git(repo, "commit", "-m", "Someone else changed " + file);
    git(repo, "push", "origin", "e2e-deploy-side:dev");
    git(repo, "checkout", "main");
  }

  static void forgetTask(Path repo, Path worktree, String branch) {
    gitQuietly(repo, "worktree", "remove", "--force", worktree.toString());
    gitQuietly(
        repo,
        "worktree",
        "remove",
        "--force",
        worktree.resolveSibling(worktree.getFileName() + "-deploy").toString());
    gitQuietly(
        repo,
        "worktree",
        "remove",
        "--force",
        worktree.resolveSibling(worktree.getFileName() + "-revert").toString());
    for (Path diffCheckout : diffCheckouts(repo)) {
      gitQuietly(repo, "worktree", "remove", "--force", diffCheckout.toString());
    }
    gitQuietly(repo, "worktree", "prune");
    gitQuietly(repo, "branch", "-D", branch);
    gitQuietly(repo, "branch", "-D", TaskBranches.deploy(branch));
    gitQuietly(repo, "branch", "-D", "jagt-revert-" + branch);
    gitQuietly(repo, "push", "origin", "--delete", branch);
  }

  private static List<Path> diffCheckouts(Path repo) {
    try {
      return git(repo, "worktree", "list", "--porcelain")
          .lines()
          .filter(line -> line.startsWith("worktree "))
          .map(line -> Path.of(line.substring("worktree ".length())))
          .filter(path -> path.getFileName().toString().startsWith("jagt-diff-"))
          .toList();
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
      return List.of();
    } catch (IOException | IllegalStateException _) {
      return List.of();
    }
  }

  static void killTmuxSessions(String tmuxCommand) {
    String listed = run(tmuxCommand, "list-sessions", "-F", "#{session_name}");
    for (String session :
        (listed == null ? "" : listed).lines().filter(E2eWorkspace::ownOrOrphaned).toList()) {
      run(tmuxCommand, "kill-session", "-t", "=" + session);
    }
  }

  private static boolean ownOrOrphaned(String session) {
    if (!session.startsWith(TMUX_PREFIX)) {
      return false;
    }
    String pid = session.substring(TMUX_PREFIX.length()).split("-", 2)[0];
    try {
      return ProcessHandle.of(Long.parseLong(pid))
          .map(handle -> !handle.isAlive() || handle.pid() == ProcessHandle.current().pid())
          .orElse(true);
    } catch (NumberFormatException _) {
      return false;
    }
  }

  static List<String> tmuxSessions(String tmuxCommand) {
    String listed = run(tmuxCommand, "list-sessions", "-F", "#{session_name}");
    if (listed == null) {
      throw new IllegalStateException(
          "tmux sessions could not be read from '"
              + tmuxCommand
              + "' (resolved to "
              + Executables.resolve(tmuxCommand)
              + "): not runnable, refused, or the"
              + " wait was interrupted. No session can be asserted from that.");
    }
    return own(listed);
  }

  private static List<String> own(String listed) {
    return listed.lines().filter(name -> name.startsWith(TMUX_SESSION)).toList();
  }

  private static @Nullable String run(String command, String... args) {
    List<String> full = new java.util.ArrayList<>(List.of(Executables.resolve(command)));
    full.addAll(List.of(args));
    try {
      Path output = Files.createTempFile("tmux-output", ".txt");
      try {
        Process process =
            new ProcessBuilder(full)
                .redirectErrorStream(true)
                .redirectOutput(output.toFile())
                .start();
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
          process.descendants().forEach(ProcessHandle::destroyForcibly);
          process.destroyForcibly();
          return null;
        }
        return process.exitValue() == 0 ? Files.readString(output) : null;
      } finally {
        Files.deleteIfExists(output);
      }
    } catch (IOException _) {
      return null;
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
      return null;
    }
  }

  private static void gitQuietly(Path cwd, String... args) {
    try {
      git(cwd, args);
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
    } catch (IOException | IllegalStateException failure) {
      // quiet by contract: a failed call must not mask the test's own failure
      LoggerFactory.getLogger(E2eWorkspace.class)
          .atDebug()
          .setMessage("git quiet")
          .addKeyValue("cause", failure)
          .log();
    }
  }

  static String git(Path cwd, String... args) throws IOException, InterruptedException {
    List<String> command = new java.util.ArrayList<>(List.of("git"));
    command.addAll(List.of(args));
    Process process =
        new ProcessBuilder(command).directory(cwd.toFile()).redirectErrorStream(true).start();
    String output = new String(process.getInputStream().readAllBytes(), UTF_8);
    if (!process.waitFor(60, TimeUnit.SECONDS) || process.exitValue() != 0) {
      throw new IllegalStateException(
          "git " + String.join(" ", args) + " failed in " + cwd + ": " + output);
    }
    return output;
  }
}
