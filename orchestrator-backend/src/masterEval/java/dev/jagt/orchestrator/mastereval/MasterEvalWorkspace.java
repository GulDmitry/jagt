package dev.jagt.orchestrator.mastereval;

import dev.jagt.orchestrator.eval.EvalEndpoints;
import dev.jagt.orchestrator.eval.EvalShards;
import dev.jagt.orchestrator.eval.ShippedRoot;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import org.slf4j.LoggerFactory;
import org.springframework.test.context.DynamicPropertyRegistry;

final class MasterEvalWorkspace {

  private static final Path TRUSTED_ROOT =
      Path.of("..", ".master-eval").toAbsolutePath().normalize();

  private static final EvalShards SHARDS = EvalShards.under(TRUSTED_ROOT, shards());

  private MasterEvalWorkspace() {}

  static int shards() {
    return Integer.getInteger("masterEval.shards", 1);
  }

  static int shard() {
    return SHARDS.claimed();
  }

  static Path root() {
    return TRUSTED_ROOT.resolve("root").resolve("shard-" + shard());
  }

  static void claim(Class<?> shardClass) throws IOException, InterruptedException {
    SHARDS.claim(shardClass);
    MasterEvalTmuxWorldModel.reapSessionsOfDeadRuns();
  }

  static synchronized void release() throws IOException, InterruptedException {
    MasterEvalTmuxWorldModel.kill(MasterEvalTmuxWorldModel.SESSION);
    SHARDS.release();
  }

  static void clean() throws IOException {
    if (!Files.exists(root())) {
      return;
    }
    try (var walk = Files.walk(root())) {
      walk.sorted(Comparator.reverseOrder())
          .forEach(path -> {
            try {
              Files.deleteIfExists(path);
            } catch (IOException leftBehind) {
              throw new UncheckedIOException("cannot delete " + path, leftBehind);
            }
          });
    }
  }

  static void registerTrustedRoot(DynamicPropertyRegistry registry, int gatePort, int deadPort)
      throws IOException {
    EvalEndpoints.register(registry, gatePort, deadPort);
    clean();
    Path root = root();
    Files.createDirectories(root);
    Files.writeString(root.resolve("mcp_client.js"), "// master eval placeholder proxy\n");
    ShippedRoot.copyInto(root);
    Files.createDirectories(root.resolve("roles/master"));
    Files.copy(
        Path.of(System.getProperty("masterEval.brief", "../roles/master/brief.md.dist")),
        root.resolve("roles/master/brief.md"),
        StandardCopyOption.REPLACE_EXISTING);
    MasterEvalFilesWorldModel.writeConfig(
        root.resolve("jagt.yml"), root.resolve("placeholder"), "roles/master/brief.md");
    registry.add("orchestrator.root", root::toString);
    registry.add("orchestrator.config-file", () -> root.resolve("jagt.yml").toString());
    registry.add("orchestrator.state-file", () -> root.resolve("state.json").toString());
  }

  static void refuseIfSomethingAnswers(int port) {
    try (var socket = new Socket()) {
      socket.connect(
          new InetSocketAddress(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), port), 500);
      throw new IllegalStateException(
          "Something is listening on 127.0.0.1:"
              + port
              + " — masterEval points its reviews there precisely because nothing should be. Move"
              + " it.");
    } catch (IOException failure) {
      LoggerFactory.getLogger(MasterEvalWorkspace.class)
          .atDebug()
          .setMessage("port free")
          .addKeyValue("port", port)
          .addKeyValue("cause", failure)
          .log();
    }
  }
}
