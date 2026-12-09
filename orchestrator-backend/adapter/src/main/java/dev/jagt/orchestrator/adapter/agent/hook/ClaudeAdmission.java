package dev.jagt.orchestrator.adapter.agent.hook;

import dev.jagt.orchestrator.adapter.agent.WorktreeWiring;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Grants a running Claude session a directory by editing the settings it rereads. */
public final class ClaudeAdmission {

  private ClaudeAdmission() {}

  /**
   * Claude rereads its settings files during a session. A path rule matches before the directory
   * exists; an additional directory and a sandbox write path are only granted once it does.
   */
  public static AgentProvisioning.Admission admit(Path worktree, Path directory) {
    Path file = worktree.resolve(".claude").resolve("settings.local.json");
    if (!Files.isRegularFile(file)) {
      return AgentProvisioning.Admission.UNPROVISIONED;
    }
    ObjectNode settings = (ObjectNode) ClaudeSettingsJson.JSON.readTree(read(file));
    boolean present = Files.isDirectory(directory);
    String path = (present ? real(directory) : directory.toAbsolutePath().normalize()).toString();
    ObjectNode permissions = settings.withObjectProperty("permissions");
    addOnce(permissions.withArrayProperty("allow"), "Read(/" + path + "/**)");
    addOnce(permissions.withArrayProperty("allow"), "Edit(/" + path + "/**)");
    if (present) {
      addOnce(permissions.withArrayProperty("additionalDirectories"), path);
      if (settings.path("sandbox").path("enabled").asBoolean(false)) {
        addOnce(
            settings
                .withObjectProperty("sandbox")
                .withObjectProperty("filesystem")
                .withArrayProperty("allowWrite"),
            path);
      }
    }
    WorktreeWiring.write(file, ClaudeSettingsJson.pretty(settings));
    return AgentProvisioning.Admission.GRANTED;
  }

  private static void addOnce(ArrayNode values, String value) {
    if (values.valueStream().noneMatch(node -> value.equals(node.asString()))) {
      values.add(value);
    }
  }

  private static Path real(Path path) {
    try {
      return path.toRealPath();
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot resolve " + path, e);
    }
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + file, e);
    }
  }
}
