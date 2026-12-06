package dev.jagt.orchestrator.stand;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

final class KindCluster {

  static final String BUILT = "jagt-stand";
  static final String RUN = "jagt-stand:run";
  static final String NEXT = "jagt-stand:next";
  static final String DEPLOYMENT = "deployment/jagt";

  private static final @Nullable String ARCHIVE = StandInputs.of("stand.imageArchive");
  private static final int DELETE_TRIES = 4;

  private final Path root;
  private final StandShell.Runner shell;
  private final StandConsole console;

  KindCluster(Path root, StandShell.Runner shell, StandConsole console) {
    this.root = root;
    this.shell = shell;
    this.console = console;
  }

  StandShell.Result run(String... command) {
    return shell.run(root, List.of(command), Map.of());
  }

  void ok(String what, String... command) {
    long began = System.nanoTime();
    StandShell.Result result = run(command);
    console.line(
        "stand step "
            + name()
            + " "
            + what
            + ": "
            + Duration.ofNanos(System.nanoTime() - began).toMillis()
            + " ms");
    if (result.exit() != 0) {
      throw new StandFailure("cannot " + what + " in " + name() + ": " + result.output());
    }
  }

  String name() {
    return root.getFileName().toString();
  }

  StandShell.Result exec(String... command) {
    List<String> args = new ArrayList<>(List.of("kubectl", "exec", DEPLOYMENT, "--"));
    args.addAll(List.of(command));
    return run(args.toArray(String[]::new));
  }

  void load(String image) {
    ok("load " + image, "kind", "load", "docker-image", image, "--name", name());
  }

  void loadRun() {
    if (ARCHIVE != null && Files.exists(Path.of(ARCHIVE))) {
      ok("load " + RUN, "kind", "load", "image-archive", ARCHIVE, "--name", name());
    } else {
      load(RUN);
    }
  }

  void delete() {
    StandShell.Result deleted = run("kind", "delete", "cluster", "--name", name());
    for (int attempt = 1; deleted.exit() != 0 && attempt < DELETE_TRIES; attempt++) {
      // Docker stops waiting for a killed node's exit after about two seconds; a loaded one exits
      // later.
      run("docker", "wait", name() + "-control-plane");
      deleted = run("kind", "delete", "cluster", "--name", name());
    }
    if (deleted.exit() != 0 && exists()) {
      throw new StandFailure(
          "cluster "
              + name()
              + " still exists: kind delete cluster exited "
              + deleted.exit()
              + ": "
              + deleted.output());
    }
  }

  void usage() {
    StandShell.Result peak =
        exec("sh", "-c", "cat /sys/fs/cgroup/memory.peak; grep usage_usec /sys/fs/cgroup/cpu.stat");
    if (peak.exit() == 0) {
      console.line(
          "stand pod " + name() + " memory.peak and cpu: " + peak.output().replace('\n', ' '));
    }
  }

  private boolean exists() {
    StandShell.Result listed = run("kind", "get", "clusters");
    return listed.exit() != 0 || listed.output().lines().anyMatch(name()::equals);
  }
}
