package dev.jagt.orchestrator.service.gate.git;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * What a {@code git config} line writes: every scope but the worktree's lands in a file the other
 * worktrees of the repository, or the human's own, share.
 */
public final class GitConfigWrites {

  private static final String WORKTREE = "--worktree";

  private static final Set<String> WRITE_FLAGS =
      Set.of(
          "--add",
          "--unset",
          "--unset-all",
          "--replace-all",
          "--rename-section",
          "--remove-section",
          "-e",
          "--edit");

  private static final Set<String> READ_FLAGS =
      Set.of("--get", "--get-all", "--get-regexp", "--get-urlmatch", "-l", "--list");

  private static final Set<String> WRITE_SUBCOMMANDS =
      Set.of("set", "unset", "edit", "rename-section", "remove-section");

  private static final Set<String> READ_SUBCOMMANDS = Set.of("get", "list");

  /** The options whose value is the next word. */
  private static final Set<String> VALUED = Set.of("-f", "--file", "--blob", "--default", "--type");

  private GitConfigWrites() {}

  /** Why the command is refused, or empty when no segment of it writes git config. */
  public static Optional<String> refusal(String command) {
    if (Stream.of(GitWords.SEPARATORS.split(command)).anyMatch(GitConfigWrites::writes)) {
      return Optional.of(
          "jagt refuses a git config write from here: the file is shared by every worktree of the"
              + " repository. The commit identity comes from the host; where a commit fails for"
              + " want of one, report outcome=question naming user.name and user.email.");
    }
    return Optional.empty();
  }

  private static boolean writes(String segment) {
    return GitWords.subcommandIn(segment, "config").map(GitConfigWrites::writesIn).orElse(false);
  }

  private static boolean writesIn(List<String> arguments) {
    List<String> words = arguments.stream().map(GitWords::bare).toList();
    if (words.contains(WORKTREE)) {
      return false;
    }
    if (words.stream().anyMatch(WRITE_FLAGS::contains)) {
      return true;
    }
    if (words.stream().anyMatch(READ_FLAGS::contains)) {
      return false;
    }
    List<String> names = names(words);
    if (names.isEmpty() || READ_SUBCOMMANDS.contains(names.getFirst())) {
      return false;
    }
    return WRITE_SUBCOMMANDS.contains(names.getFirst()) || names.size() >= 2;
  }

  private static List<String> names(List<String> words) {
    List<String> names = new ArrayList<>();
    Iterator<String> each = words.iterator();
    while (each.hasNext()) {
      String word = each.next();
      if (VALUED.contains(word)) {
        if (each.hasNext()) {
          each.next();
        }
      } else if (!word.startsWith("-")) {
        names.add(word);
      }
    }
    return names;
  }
}
