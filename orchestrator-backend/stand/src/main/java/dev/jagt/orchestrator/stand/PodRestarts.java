package dev.jagt.orchestrator.stand;

import java.time.Duration;

final class PodRestarts {

  private final KindCluster cluster;
  private final PortForward forward;
  private final StandBoard board;
  private final Duration startup;

  PodRestarts(KindCluster cluster, PortForward forward, StandBoard board, Duration startup) {
    this.cluster = cluster;
    this.forward = forward;
    this.board = board;
    this.startup = startup;
  }

  boolean killJvm() {
    StandShell.Result killed = cluster.exec("pkill", "-f", UnitInspection.JAR);
    if (killed.exit() != 0) {
      throw new StandFailure("jagt's JVM was not running in its pod: " + killed.output());
    }
    return BoardWait.down(board, startup);
  }

  void upgrade() {
    forward.stop();
    cluster.ok("tag the new image", "docker", "tag", KindCluster.RUN, KindCluster.NEXT);
    cluster.load(KindCluster.NEXT);
    cluster.ok(
        "set the new image",
        "kubectl",
        "set",
        "image",
        KindCluster.DEPLOYMENT,
        "jagt=" + KindCluster.NEXT);
    cluster.ok(
        "roll out the new image",
        "kubectl",
        "rollout",
        "status",
        KindCluster.DEPLOYMENT,
        "--timeout=300s");
  }

  void deletePod() {
    forward.stop();
    cluster.ok("delete the pod", "kubectl", "delete", "pod", "-l", "app=jagt", "--wait=true");
  }
}
