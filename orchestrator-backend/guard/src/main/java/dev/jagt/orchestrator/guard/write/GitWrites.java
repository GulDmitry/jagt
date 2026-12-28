package dev.jagt.orchestrator.guard.write;

import dev.jagt.orchestrator.guard.shell.Invocation;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/** Reads whether a git call changes a tree, a ref or the index. */
public final class GitWrites {

  private static final Set<String> VALUED_OPTIONS = Set.of("-C", "-c", "--git-dir", "--work-tree");
  private static final Set<String> ALWAYS =
      Set.of(
          "commit",
          "push",
          "reset",
          "checkout",
          "switch",
          "restore",
          "clean",
          "merge",
          "rebase",
          "cherry-pick",
          "revert",
          "add",
          "apply",
          "rm",
          "mv");
  private static final Set<String> STASH_WRITES =
      Set.of("push", "pop", "drop", "apply", "clear", "save", "branch", "create", "store");
  private static final Set<String> TAG_OPTIONS = Set.of("-d", "-a", "-f", "-s");
  private static final Set<String> WORKTREE_WRITES = Set.of("add", "remove");
  private static final Map<String, Predicate<String>> SUBCOMMAND_WRITES =
      Map.of(
          "stash", next -> next.isEmpty() || STASH_WRITES.contains(next),
          "tag", next -> TAG_OPTIONS.contains(next) || (!next.isEmpty() && !next.startsWith("-")),
          "branch", next -> "-d".equals(next) || "-D".equals(next),
          "worktree", WORKTREE_WRITES::contains);

  private GitWrites() {}

  /** The index of the subcommand, after the options git takes before it. */
  public static int subcommandAt(List<String> args) {
    int at = 0;
    while (at < args.size() && args.get(at).startsWith("-")) {
      at += VALUED_OPTIONS.contains(args.get(at)) ? 2 : 1;
    }
    return at;
  }

  static Optional<List<String>> read(Invocation invocation) {
    return writes(invocation.args()) ? Optional.of(List.of()) : Optional.empty();
  }

  static boolean writes(List<String> args) {
    int at = subcommandAt(args);
    if (at >= args.size()) {
      return false;
    }
    String subcommand = args.get(at);
    String next = at + 1 < args.size() ? args.get(at + 1) : "";
    return ALWAYS.contains(subcommand) || subcommandWrites(subcommand, next);
  }

  private static boolean subcommandWrites(String subcommand, String next) {
    return SUBCOMMAND_WRITES.getOrDefault(subcommand, _ -> false).test(next);
  }
}
