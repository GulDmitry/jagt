package dev.jagt.orchestrator.stand;

import java.nio.file.Path;
import java.util.List;

final class SeedPod {

  static final Path FIXTURES = Path.of("/data/stand");

  private static final List<String> SEEDED =
      List.of("jagt.yml", "password-hash", "fake-claude.sh", "origin.git");

  private final KindCluster cluster;
  private final Path root;

  SeedPod(KindCluster cluster, Path root) {
    this.cluster = cluster;
    this.root = root;
  }

  void seed() {
    start();
    cluster.ok(
        "make the fixtures folder",
        "kubectl",
        "exec",
        "seed",
        "--",
        "mkdir",
        "-p",
        FIXTURES.toString());
    for (String name : SEEDED) {
      cluster.ok(
          "copy " + name,
          "kubectl",
          "cp",
          root.resolve(name).toString(),
          "seed:" + FIXTURES.resolve(name));
    }
    cluster.ok("remove the seed pod", "kubectl", "delete", "pod", "seed", "--wait=true");
  }

  String readState() {
    start();
    StandShell.Result read =
        cluster.run("kubectl", "exec", "seed", "--", "cat", "/data/jagt/state.json");
    cluster.ok("remove the seed pod", "kubectl", "delete", "pod", "seed", "--wait=true");
    if (read.exit() != 0) {
      throw new StandFailure("cannot read state.json in " + cluster.name() + ": " + read.output());
    }
    return read.output();
  }

  private void start() {
    cluster.ok("start the seed pod", "kubectl", "apply", "-f", root.resolve("seed.yml").toString());
    cluster.ok(
        "await the seed pod",
        "kubectl",
        "wait",
        "--for=condition=Ready",
        "pod/seed",
        "--timeout=180s");
  }
}
