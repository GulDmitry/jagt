package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.port.agent.AgentWorktree;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import org.jspecify.annotations.Nullable;

/**
 * What every agent driver writes into a fresh worktree: files and links, never over the project's.
 */
public final class WorktreeWiring {

  private WorktreeWiring() {}

  /** A fresh worktree holds nothing but the checkout; jagt's own plumbing is written as links. */
  public static boolean broughtByCheckout(Path file) {
    return Files.exists(file, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(file);
  }

  /**
   * For a CLI that can only SPAWN an MCP server. Call it ONLY from such a runtime: linking the
   * proxy for everybody is what makes Node a prerequisite.
   */
  public static void linkStdioProxy(AgentWorktree worktree) {
    symlink(
        worktree.path().resolve("mcp_client.js"),
        worktree.orchestratorRoot().resolve("mcp_client.js"));
  }

  public static String shellQuote(@Nullable String s) {
    return "'" + (s == null ? "" : s).replace("'", "'\\''") + "'";
  }

  /** Replaces an existing link, so re-provisioning a worktree is idempotent. */
  public static void symlink(Path link, Path target) {
    if (broughtByCheckout(link)) {
      throw new IllegalStateException(
          "Cannot wire the agent: the repository ships its own "
              + link.getFileName()
              + ", and jagt needs that name.");
    }
    try {
      Files.deleteIfExists(link);
      Files.createSymbolicLink(link, target);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot create symlink " + link + " -> " + target, e);
    }
  }

  public static void write(Path file, String content) {
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, content);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot write " + file, e);
    }
  }
}
