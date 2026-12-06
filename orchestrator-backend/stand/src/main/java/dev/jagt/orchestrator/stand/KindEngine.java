package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public final class KindEngine implements JagtEngine {

  private static final Path MANIFEST =
      Path.of(StandInputs.of("stand.repo", "../..")).resolve("examples/kubernetes.yml");
  private static final int JAGT_PORT = 8290;
  private static final Duration LONG = Duration.ofMinutes(10);
  private static final Duration STARTUP = Duration.ofMinutes(5);

  private final Path root;
  private final int port;
  private final StandBoard board;
  private final KindCluster cluster;
  private final PortForward forward;
  private final PodRestarts restarts;
  private final KindManifests manifests;
  private final SeedPod seed;
  private final KindInspection inspection;
  private final Duration startup;

  public KindEngine(
      Path root,
      int port,
      StandBoard board,
      StandShell.Runner shell,
      Forwarder forwarder,
      Setup setup,
      StandConsole console) {
    this.root = root;
    this.port = port;
    this.board = board;
    this.cluster = new KindCluster(root, shell, console);
    this.forward = new PortForward(root, port, forwarder);
    this.restarts = new PodRestarts(cluster, forward, board, setup.startup());
    this.manifests = new KindManifests(setup.manifest());
    this.seed = new SeedPod(cluster, root);
    this.inspection = new KindInspection(root, cluster, seed, console);
    this.startup = setup.startup();
  }

  public static KindEngine start(
      Path root, int port, StandBoard board, Map<String, String> env, StandConsole console) {
    Map<String, String> kube = Map.of("KUBECONFIG", root.resolve("kubeconfig").toString());
    StandShell.Runner shell = (cwd, command, _) -> StandShell.run(cwd, command, kube, LONG);
    Forwarder forwarder = new Owned(kube);
    return new KindEngine(
            root, port, board, shell, forwarder, new Setup(MANIFEST, STARTUP), console)
        .up();
  }

  // whatever a start step throws, the cluster is abandoned, then rethrown
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  public KindEngine up() {
    try {
      cluster.ok(
          "create the cluster",
          "kind",
          "create",
          "cluster",
          "--name",
          cluster.name(),
          "--wait",
          "180s");
      cluster.ok("tag the image", "docker", "tag", KindCluster.BUILT, KindCluster.RUN);
      cluster.loadRun();
      manifests.write(root);
      cluster.ok(
          "apply the manifest",
          "kubectl",
          "apply",
          "-f",
          root.resolve("kubernetes.yml").toString());
      seed.seed();
      cluster.ok("start the pod", "kubectl", "scale", KindCluster.DEPLOYMENT, "--replicas=1");
      return awaitReady();
    } catch (IOException e) {
      throw Abandoned.of(
          new StandFailure("cannot write the manifests under " + root, e), this::close);
    } catch (RuntimeException e) {
      throw Abandoned.of(e, this::close);
    }
  }

  @Override
  public int port() {
    return port;
  }

  @Override
  public StandBoard board() {
    return board;
  }

  @Override
  public JagtInspection inspection() {
    return inspection;
  }

  @Override
  public int fromOutside(String path, Map<String, String> headers, @Nullable String body) {
    String ip =
        cluster
            .run(
                "kubectl",
                "get",
                "pod",
                "-l",
                "app=jagt",
                "-o",
                "jsonpath={.items[0].status.podIP}")
            .output()
            .strip();
    String base = "http://" + ip + ":" + JAGT_PORT;
    List<String> curl =
        new ArrayList<>(List.of("curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-H"));
    curl.add("Origin: " + base);
    headers.forEach((name, value) -> curl.addAll(List.of("-H", name + ": " + value)));
    if (body != null) {
      curl.addAll(List.of("--data", body));
    }
    curl.add(base + path);
    return Integer.parseInt(cluster.exec(curl.toArray(String[]::new)).output().strip());
  }

  @Override
  public JagtEngine restart(Restart how) {
    inspection.logs();
    RunOutputs.keep(root);
    inspection.capture("before-restart");
    switch (how) {
      case JVM -> {
        if (!restarts.killJvm()) {
          throw Abandoned.of(
              new StandFailure("jagt did not stop on port " + port + " in " + cluster.name()),
              this::close);
        }
      }
      case UNIT -> restarts.deletePod();
      default -> restarts.upgrade();
    }
    KindEngine ready = awaitReady();
    inspection.capture("after-restart");
    return ready;
  }

  @Override
  public void terminate() {
    forward.stop();
    cluster.ok("stop the pod", "kubectl", "scale", KindCluster.DEPLOYMENT, "--replicas=0");
    cluster.ok(
        "await the pod's exit",
        "kubectl",
        "wait",
        "--for=delete",
        "pod",
        "-l",
        "app=jagt",
        "--timeout=120s");
  }

  @Override
  public void close() {
    inspection.logs();
    cluster.usage();
    forward.close();
    cluster.delete();
  }

  private KindEngine awaitReady() {
    if (!BoardWait.up(board, startup, forward::ensure)) {
      throw Abandoned.of(
          new StandFailure(
              "jagt did not come up on port " + port + " in " + cluster.name() + "; read " + root),
          this::close);
    }
    return this;
  }

  public record Setup(Path manifest, Duration startup) {}

  @FunctionalInterface
  public interface Forwarder extends AutoCloseable {
    Process open(Path root, int port) throws IOException;

    @Override
    default void close() {}
  }

  private static final class Owned implements Forwarder {

    private final ChildProcesses children = new ChildProcesses();
    private final Map<String, String> env;

    Owned(Map<String, String> env) {
      this.env = env;
    }

    @Override
    public Process open(Path dir, int local) throws IOException {
      ProcessBuilder builder =
          new ProcessBuilder(
                  "kubectl",
                  "port-forward",
                  "--address",
                  InetAddress.getLoopbackAddress().getHostAddress(),
                  "svc/jagt",
                  local + ":" + JAGT_PORT)
              .directory(dir.toFile())
              .redirectErrorStream(true)
              .redirectOutput(dir.resolve("forward.log").toFile());
      builder.environment().putAll(env);
      return children.spawn(builder);
    }

    @Override
    public void close() {
      children.close();
    }
  }
}
