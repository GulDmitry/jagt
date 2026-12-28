package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.adapter.host.RunningProcesses;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongPredicate;

public final class StandCleanup {

  private final StandConsole console;

  StandCleanup(StandConsole console) {
    this.console = console;
  }

  public static void main(String[] args) {
    clean(Path.of(args[0]), Path.of(args[1]), StandShell::run);
  }

  static void clean(Path base, Path failedDir, StandShell.Runner shell) {
    LongPredicate alive =
        pid -> RunningProcesses.handle(pid).map(ProcessHandle::isAlive).orElse(false);
    StandRoots.Plan plan = StandRoots.plan(base, alive);
    plan.dead().forEach(found -> stop(found, shell));
    StandTmuxServers.stopOrphaned(base);
    StandConsole console = new StandConsole(System.out);
    StandTraces.Removed removed =
        new StandCleanup(console).sweep(plan, failedDir, StandTraces.ofTheHuman(base), alive);
    console.line(
        "stand cleanup: removed "
            + plan.dead().size()
            + " roots, "
            + removed.trust()
            + " trust entries, "
            + removed.transcripts()
            + " transcript directories");
  }

  StandTraces.Removed sweep(
      StandRoots.Plan plan, Path failedDir, StandTraces traces, LongPredicate alive) {
    for (StandRoots.Found found : plan.dead()) {
      if (found.marker().failed()) {
        console.line(
            "failed stand run "
                + found.marker().scenario()
                + " evidence: "
                + StandEvidence.keep(found.root(), found.marker().scenario(), failedDir)
                    .toAbsolutePath());
      }
      StandShell.deleteRoot(found.root());
    }
    return traces.remove(root -> !alive.test(StandRoots.pidOf(root)));
  }

  static void stop(StandRoots.Found found, StandShell.Runner shell) {
    StandMarker marker = found.marker();
    if (!marker.container().isEmpty()) {
      shell.run(
          found.root(),
          List.of("docker", "compose", "-p", marker.container(), "down", "-v", "--remove-orphans"),
          Map.of());
    }
    if (!marker.cluster().isEmpty()) {
      shell.run(
          found.root(), List.of("kind", "delete", "cluster", "--name", marker.cluster()), Map.of());
    }
    jagt(marker).ifPresent(StandShell::stopTree);
    StandTmux.kill(found.root());
  }

  private static Optional<ProcessHandle> jagt(StandMarker marker) {
    String port = "--server.port=" + marker.port();
    return RunningProcesses.handle(marker.jagtPid())
        .filter(ProcessHandle::isAlive)
        .filter(handle ->
            handle
                .info()
                .arguments()
                .map(arguments -> List.of(arguments).contains(port))
                .orElse(false));
  }
}
