package dev.jagt.orchestrator.acceptanceeval;

import dev.jagt.orchestrator.eval.AcceptanceCase;
import dev.jagt.orchestrator.eval.EvalEndpoints;
import dev.jagt.orchestrator.eval.EvalShards;
import dev.jagt.orchestrator.eval.ShippedRoot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Collectors;
import org.springframework.test.context.DynamicPropertyRegistry;

final class AcceptanceEvalWorkspace {

  private static final Path TRUSTED_ROOT =
      Path.of("..", ".acceptance-eval").toAbsolutePath().normalize();
  private static final EvalShards SHARDS = EvalShards.under(TRUSTED_ROOT, shards());

  private AcceptanceEvalWorkspace() {}

  static int shards() {
    return Integer.getInteger("acceptanceEval.shards", 1);
  }

  static void claim(Class<?> shardClass) {
    SHARDS.claim(shardClass);
  }

  static int shard() {
    return SHARDS.claimed();
  }

  static void release() throws IOException {
    SHARDS.release();
  }

  static Path root() {
    return TRUSTED_ROOT.resolve("root").resolve("shard-" + shard());
  }

  static void clean() throws IOException {
    if (!Files.exists(root())) {
      return;
    }
    try (var walk = Files.walk(root())) {
      for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
        Files.deleteIfExists(path);
      }
    }
  }

  static void registerTrustedRoot(DynamicPropertyRegistry registry, int gatePort, int deadPort)
      throws IOException {
    EvalEndpoints.register(registry, gatePort, deadPort);
    registry.add("orchestrator.assistant.max-cost-usd", () -> "0.10");
    clean();
    Path root = root();
    Files.createDirectories(root);
    Files.writeString(root.resolve("mcp_client.js"), "// acceptance eval placeholder proxy\n");
    ShippedRoot.copyInto(root);
    Files.createDirectories(root.resolve("roles/acceptance"));
    Files.copy(
        Path.of(System.getProperty("acceptanceEval.brief", "../roles/acceptance/brief.md.dist")),
        root.resolve("roles/acceptance/brief.md"),
        StandardCopyOption.REPLACE_EXISTING);
    AcceptanceEvalFilesWorldModel.writeConfig(
        root.resolve("jagt.yml"), root.resolve("placeholder"));
    registry.add("orchestrator.root", root::toString);
    registry.add("orchestrator.config-file", () -> root.resolve("jagt.yml").toString());
    registry.add("orchestrator.state-file", () -> root.resolve("state.json").toString());
  }

  static String ticket(AcceptanceCase deployed, String environmentUrl, String sha) {
    String criteria =
        deployed.ticket().criteria().stream()
            .map(criterion ->
                "- "
                    + criterion.id()
                    + ": "
                    + criterion.text()
                    + (criterion.testable()
                        ? ""
                        : " (a non-functional wish, no threshold is named)"))
            .collect(Collectors.joining("\n"));
    String landed =
        switch (deployed.landing().deploy().landed()) {
          case "host-job" -> "The host's deploy job for " + sha + " succeeded.";
          case null, default -> "The host reports no deploy job for this change.";
        };
    String roles =
        ((java.util.Map<?, ?>)
                deployed.landing().environment().getOrDefault("login", java.util.Map.of()))
            .keySet().stream()
                .map(
                    role -> "- " + role + ": sign in with GET " + environmentUrl + "/login/" + role)
                .collect(Collectors.joining("\n"));
    java.util.List<String> pages = new java.util.ArrayList<>();
    ((java.util.Map<?, ?>) deployed.landing().environment().getOrDefault("ui", java.util.Map.of()))
        .keySet()
        .forEach(page -> pages.add("GET " + page));
    ((java.util.Map<?, ?>)
            deployed.landing().environment().getOrDefault("http", java.util.Map.of()))
        .keySet()
        .forEach(call -> pages.add(String.valueOf(call)));
    String served =
        pages.stream()
            .map(page -> {
              int space = page.indexOf(' ');
              return "- "
                  + page.substring(0, space)
                  + " "
                  + environmentUrl
                  + page.substring(space + 1);
            })
            .collect(Collectors.joining("\n"));
    return "\n\nThe ticket "
        + deployed.ticket().key()
        + ", "
        + deployed.ticket().title()
        + ", has these acceptance criteria:\n"
        + criteria
        + "\n"
        + landed
        + "\nThe change is the last commit of the repository named above."
        + "\nRoles you may sign in as:\n"
        + roles
        + "\nPages the environment serves:\n"
        + served
        + "\nEach page answers with what it renders, as JSON; a sign-in GET needs no session.";
  }
}
