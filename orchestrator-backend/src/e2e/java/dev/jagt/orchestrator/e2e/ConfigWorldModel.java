package dev.jagt.orchestrator.e2e;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

final class ConfigWorldModel {

  private ConfigWorldModel() {}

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
            .formatted(configured, TmuxWorldModel.TMUX_SESSION, viewMode, autoReview));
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
}
