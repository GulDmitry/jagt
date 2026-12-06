package dev.jagt.orchestrator.adapter.agent.trust;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.function.BinaryOperator;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * A directory Claude has never run in is untrusted, and it discards that directory's whole
 * permission file until a human accepts the trust dialog — so an unattended session stops at
 * prompts nobody answers, and every worktree is such a directory. Claude writes this file too,
 * under a lock this cannot take, so the read and the replace stay adjacent and anything unexpected
 * in it costs the flag rather than the file. Every jagt process on the machine takes a lock of its
 * own around them. A home that never ran Claude also stops at its first-run picker until the file
 * says onboarding is done.
 */
@Slf4j
public final class ClaudeTrust {

  private static final JsonMapper JSON =
      JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
  private static final String PROJECTS = "projects";
  private static final String TRUSTED = "hasTrustDialogAccepted";
  private static final String ONBOARDED = "hasCompletedOnboarding";
  private static final String UNTRUSTED = "worktree left untrusted";
  private static final String STALE = "trust entry orphaned";
  private static final int ATTEMPTS = 3;

  private ClaudeTrust() {}

  /**
   * Relocating the whole directory is supported, so a human who did must not silently lose the
   * answer.
   */
  public static Path configFile(HostMachine host) {
    return ClaudeConfigDir.of(host.env(ClaudeConfigDir.VARIABLE), host.home())
        .resolve(".claude.json");
  }

  public static void accept(Path configFile, Path worktree) {
    rewrite(configFile, worktree, ClaudeTrust::accepted, UNTRUSTED);
  }

  /**
   * Claude rewrites this file from its own copy, outside the lock, so a flag written may be gone by
   * the launch.
   */
  public static void reaccept(Path configFile, Path worktree) {
    for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
      accept(configFile, worktree);
      if (trusted(configFile, worktree)) {
        return;
      }
    }
    log.atWarn()
        .setMessage("trust flag kept being lost")
        .addKeyValue("file", configFile)
        .addKeyValue("worktree", worktree)
        .addKeyValue("attempts", ATTEMPTS)
        .addKeyValue("effect", UNTRUSTED)
        .log();
  }

  private static boolean trusted(Path configFile, Path worktree) {
    try {
      return JSON.readTree(Files.readString(configFile))
          .path(PROJECTS)
          .path(resolved(worktree))
          .path(TRUSTED)
          .asBoolean(false);
    } catch (IOException | JacksonException _) {
      return false;
    }
  }

  /** Called while the worktree still exists, so the key matches the one Claude wrote. */
  public static void forget(Path configFile, Path worktree) {
    rewrite(configFile, worktree, ClaudeTrust::forgotten, STALE);
  }

  /** Null rather than the unchanged text, so a file nothing was added to is never rewritten. */
  static @Nullable String accepted(String config, String worktree) {
    ObjectNode root = object(config, worktree, UNTRUSTED);
    if (root == null) {
      return null;
    }
    ObjectNode projects =
        root.path(PROJECTS).isObject() ? (ObjectNode) root.get(PROJECTS) : root.putObject(PROJECTS);
    ObjectNode entry =
        projects.path(worktree).isObject()
            ? (ObjectNode) projects.get(worktree)
            : projects.putObject(worktree);
    if (entry.path(TRUSTED).asBoolean(false) && root.path(ONBOARDED).asBoolean(false)) {
      return null;
    }
    root.put(ONBOARDED, true);
    entry.put(TRUSTED, true);
    return JSON.writeValueAsString(root);
  }

  /** The whole entry: a retired worktree is a path nothing will ever run in again. */
  static @Nullable String forgotten(String config, String worktree) {
    ObjectNode root = object(config, worktree, STALE);
    if (root == null || !root.path(PROJECTS).isObject()) {
      return null;
    }
    ObjectNode projects = (ObjectNode) root.get(PROJECTS);
    if (projects.remove(worktree) == null) {
      return null;
    }
    return JSON.writeValueAsString(root);
  }

  private static @Nullable ObjectNode object(String config, String worktree, String effect) {
    JsonNode parsed = JSON.readTree(config.isBlank() ? "{}" : config);
    if (!parsed.isObject()) {
      log.atWarn()
          .setMessage("trust config unusable")
          .addKeyValue("worktree", worktree)
          .addKeyValue("cause", parsed.getNodeType())
          .addKeyValue("effect", effect)
          .log();
      return null;
    }
    return (ObjectNode) parsed;
  }

  private static synchronized void rewrite(
      Path configFile, Path worktree, BinaryOperator<String> edit, String effect) {
    try (FileChannel channel =
            FileChannel.open(
                lockFile(configFile), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock _ = channel.lock()) {
      String current = Files.exists(configFile) ? Files.readString(configFile) : "{}";
      String updated = edit.apply(current, resolved(worktree));
      if (updated == null) {
        return;
      }
      AtomicFiles.write(configFile, updated.getBytes(StandardCharsets.UTF_8));
    } catch (IOException | JacksonException e) {
      log.atWarn()
          .setMessage("trust config write failed")
          .addKeyValue("file", configFile)
          .addKeyValue("worktree", worktree)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", effect)
          .log();
    }
  }

  private static Path lockFile(Path configFile) {
    return configFile.resolveSibling(configFile.getFileName() + ".jagt-lock");
  }

  /**
   * Claude keys the entry by the resolved working directory, which no symlink survives; a worktree
   * already deleted must still answer the same key, so its surviving parent resolves it.
   */
  private static String resolved(Path worktree) {
    try {
      return worktree.toRealPath().toString();
    } catch (IOException _) {
      Path parent = worktree.getParent();
      if (parent == null) {
        return worktree.toString();
      }
      try {
        return parent.toRealPath().resolve(worktree.getFileName()).toString();
      } catch (IOException _) {
        return worktree.toString();
      }
    }
  }
}
