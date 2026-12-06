package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class KindInspection implements UnitInspection {

  private static final List<List<String>> PROBES =
      List.of(
          List.of("kubectl", "get", "pod", "-l", "app=jagt", "-o", "yaml"),
          List.of("tmux", "list-sessions"),
          List.of("ps", "-ef"));

  private final Path root;
  private final KindCluster cluster;
  private final SeedPod seed;
  private final StandConsole console;

  KindInspection(Path root, KindCluster cluster, SeedPod seed, StandConsole console) {
    this.root = root;
    this.cluster = cluster;
    this.seed = seed;
    this.console = console;
  }

  @Override
  public Path data() {
    return Path.of("/data");
  }

  @Override
  public StandShell.Result exec(String... command) {
    return cluster.exec(command);
  }

  @Override
  public String log() {
    return cluster.run("kubectl", "logs", KindCluster.DEPLOYMENT, "--tail=-1").output();
  }

  @Override
  public void logs() {
    try {
      Files.writeString(root.resolve("jagt.out"), log());
    } catch (IOException e) {
      throw new StandFailure("cannot write the pod log under " + root, e);
    }
  }

  @Override
  public String state() {
    return seed.readState();
  }

  // a probe is a diagnostic: whatever one throws, the others still run
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  void capture(String phase) {
    StringBuilder text = new StringBuilder();
    for (List<String> probe : PROBES) {
      try {
        String[] command = probe.toArray(String[]::new);
        StandShell.Result result =
            "kubectl".equals(probe.getFirst()) ? cluster.run(command) : exec(command);
        text.append("=== ")
            .append(String.join(" ", probe))
            .append(" exit ")
            .append(result.exit())
            .append('\n')
            .append(result.output())
            .append('\n');
      } catch (RuntimeException e) {
        console.line(
            "stand capture failed: phase=" + phase + " probe=" + probe.getFirst() + " cause=" + e);
      }
    }
    try {
      Files.writeString(root.resolve("pod-" + phase + ".txt"), text.toString());
    } catch (IOException e) {
      console.line("stand capture failed: phase=" + phase + " cause=" + e);
    }
  }
}
