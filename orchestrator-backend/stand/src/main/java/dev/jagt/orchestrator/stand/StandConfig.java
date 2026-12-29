package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import org.jspecify.annotations.Nullable;

public final class StandConfig {

  private static final Path FLOWS = Path.of("src/stand/resources/flows").toAbsolutePath();
  private static final String PASSWORD_SECRET = "${file:/run/secrets/jagt_password_hash}";

  private StandConfig() {}

  public static void write(
      Path shipped,
      Path root,
      Target target,
      String session,
      StandMode mode,
      @Nullable Replay replay) {
    try {
      install(shipped, root);
      Target reviewed = target;
      if (replay != null && replay.reviews() != null) {
        reviewing(root, replay.reviews());
        reviewed = target.reviewed(replay.reviews());
      }
      Path servers = root.resolve("servers.json");
      Files.writeString(
          servers,
          """
          {"mcpServers":{"stand-host":{"type":"http","url":"%s"}}}
          """
              .formatted(target.mcpUrl()));
      Files.writeString(
          root.resolve("jagt.yml"),
          jagtYml(reviewed, servers, session, mode, replay, acceptance(root, replay)));
    } catch (IOException e) {
      throw new StandFailure("cannot write the stand configuration under " + root, e);
    }
  }

  private static void reviewing(Path root, Reviews reviews) throws IOException {
    shim(root, "gh", reviews.hostUrl());
    if (reviews.posts() == Posts.OTHERS) {
      Files.writeString(
          Files.createDirectories(root.resolve("roles/code-reviewer")).resolve("review.yml"),
          "post:\n  others: true\n");
    }
  }

  /** Puts the stand's {@code glab} first on the PATH of a run under {@code root}. */
  public static void glab(Path root, String hostUrl) throws IOException {
    shim(root, "glab", hostUrl);
  }

  private static void shim(Path root, String command, String hostUrl) throws IOException {
    Path script = Files.createDirectories(root.resolve("bin")).resolve(command);
    Files.writeString(
        script,
        ServerFixtures.resource("/server/fake-" + command + ".sh").replace("@HOST@", hostUrl));
    Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwxr-xr-x"));
  }

  public static void install(Path shipped, Path root) throws IOException {
    try (var dists = Files.newDirectoryStream(shipped, "*.dist")) {
      for (Path file : dists) {
        Files.copy(file, root.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
      }
    }
    Path roles = shipped.resolve("roles");
    try (var files = Files.walk(roles)) {
      for (Path file :
          (Iterable<Path>)
              files.filter(Files::isRegularFile).filter(candidate -> shipped(roles, candidate))
                  ::iterator) {
        Path placed = root.resolve("roles").resolve(roles.relativize(file).toString());
        Files.createDirectories(placed.getParent());
        Files.copy(file, placed, StandardCopyOption.REPLACE_EXISTING);
      }
    }
  }

  private static boolean shipped(Path roles, Path file) {
    Path inRole = roles.relativize(file);
    return file.getFileName().toString().endsWith(".dist")
        || (inRole.getNameCount() > 2 && "eval".equals(inRole.getName(1).toString()));
  }

  private static String jagtYml(
      Target target,
      Path servers,
      String session,
      StandMode mode,
      @Nullable Replay replay,
      String acceptance) {
    return """
    orchestrator:
      %s
      projects:
        proj: { %s, baseBranch: origin/main, deployBranch: dev, verifyCommand: ["./check.sh"] }
      startupChecks: false
      terminal: none
      viewer: { session: "%s", viewMode: shared, keepViewer: false }
      agent:
        cli: %s
        tiers: [{ model: sonnet }]
        autoplan: { enabled: false }
        visualize: { enabled: false }
        diagnose: { enabled: false }
        %s
      claude: { mcpConfig: "%s" }
      agentAllowedTools: mcp__stand-host
      assistant:
        model: haiku
        allowedTools: [mcp__stand-host]
        mcpConfig: "%s"
      master: { mode: %s, mine: [], model: sonnet }
      autoReview: { enabled: true, minIntervalMinutes: 1, maxIntervalMinutes: 2 }
      tracker: { mode: "off" }
      replay: { file: "%s" }
      %s
      %s
    %s
    """
        .formatted(
            replay == null ? "" : "codeHost: replay",
            target.project(),
            session,
            replay == null ? "claude" : "replay",
            target.sandbox(),
            servers,
            servers,
            mode.id(),
            replay == null ? "" : replay.recording(),
            acceptance,
            target.orchestrator(),
            target.server());
  }

  private static String acceptance(Path root, @Nullable Replay replay) throws IOException {
    if (replay == null
        || !Files.readString(replay.recording()).contains("\"kind\":\"ACCEPTANCE_CHECK\"")) {
      return "";
    }
    Path flows = Files.createDirectories(root.resolve("flows"));
    try (var files = Files.list(FLOWS)) {
      for (Path file : (Iterable<Path>) files::iterator) {
        Files.copy(
            file,
            flows.resolve(file.getFileName().toString()),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.COPY_ATTRIBUTES);
      }
    }
    Files.writeString(
        root.resolve("roles/acceptance/role.yml"),
        """
        environments: [{ url: "%s" }]
        flows: { driver: playwright, path: "%s", command: ["%s"] }
        """
            .formatted(replay.appUrl(), flows, flows.resolve("flows.sh")));
    return "roles: { acceptance: { enabled: true } }";
  }

  public enum Posts {
    NONE,
    OWN,
    OTHERS
  }

  public record Reviews(String hostUrl, Path origin, Posts posts) {

    static final String HOST = "stand.example";

    String project() {
      return ", url: \"file://" + origin + "\", codeHost: github, codeHostName: \"" + HOST + "\"";
    }
  }

  public record Replay(Path recording, String appUrl, @Nullable Reviews reviews) {}

  public record Target(
      String project, String mcpUrl, String orchestrator, String sandbox, String server) {

    public static Target local(Path repo, String mcpUrl) {
      return new Target("path: \"" + repo + "\"", mcpUrl, "", "", "");
    }

    Target reviewed(Reviews reviews) {
      return new Target(project + reviews.project(), mcpUrl, orchestrator, sandbox, server);
    }

    public static Target container(Path root, String mcpUrl, String publicUrl) {
      return new Target(
          "url: \"file://" + root.resolve("origin.git") + "\"",
          mcpUrl,
          "auth: { mode: password, passwordHash: \""
              + PASSWORD_SECRET
              + "\" }\n"
              + "  usageLimits: { enabled: false }\n"
              + "  platform: linux\n"
              + "  notifier: none\n"
              + "  keepAwake: none\n"
              + "  editor: none",
          "sandbox: { enabled: false }",
          "server: { address: 0.0.0.0, publicUrl: \"" + publicUrl + "\" }");
    }
  }
}
