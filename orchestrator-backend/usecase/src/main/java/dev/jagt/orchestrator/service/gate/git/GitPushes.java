package dev.jagt.orchestrator.service.gate.git;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** What a {@code git push} line may name: the task's own branch, not deleted, not forced bare. */
public final class GitPushes {

  private static final List<String> PUSH_OPT_ARG =
      List.of("-o", "--push-option", "--repo", "--receive-pack", "--exec");

  /** git takes any prefix of a long option, and {@code d} inside a bundle of short ones. */
  private static final Pattern DELETE =
      Pattern.compile("--d(e(l(e(te?)?)?)?)?|-[a-zA-Z]*d[a-zA-Z]*");

  /** What the branch a worktree is on is called, so a push of it is a push of the task's branch. */
  private static final String CURRENT_BRANCH = "HEAD";

  private static final Pattern ESCAPED = Pattern.compile("\\\\(.)");
  private static final Pattern OUTER_QUOTES = Pattern.compile("^[\"']|[\"']$");
  private static final Pattern FORCE = Pattern.compile("--force|-[a-zA-Z]*f[a-zA-Z]*");

  /**
   * Where the line may leave the task's branch or worktree, HEAD is no longer known to be the
   * task's branch.
   */
  private static final Pattern HEAD_MOVES =
      Pattern.compile(
          "\\b(cd|pushd|checkout|switch|GIT_DIR|GIT_WORK_TREE)\\b"
              + "|(^|\\s)(-C|--git-dir|--work-tree)(\\s|=)");

  private GitPushes() {}

  public static Optional<String> pushRefusal(String line, String command, String taskBranch) {
    boolean headIsTheTask = !HEAD_MOVES.matcher(command).find();
    String escapesQuoted =
        ESCAPED
            .matcher(line.replace("\\\n", " ").replace("''", "").replace("\"\"", ""))
            .replaceAll("\"$1\"");
    return Stream.of(GitWords.SEPARATORS.split(escapesQuoted))
        .map(segment ->
            GitWords.subcommandIn(segment, "push")
                .flatMap(push -> refuse(push, taskBranch, headIsTheTask)))
        .flatMap(Optional::stream)
        .findFirst();
  }

  /** A config before the subcommand may rewrite where a push lands. */
  public static boolean configuresPush(String segment) {
    List<String> words =
        Stream.of(GitWords.WHITESPACE.split(segment.trim())).map(GitWords::bare).toList();
    for (int at = 0; at < words.size(); at++) {
      int subcommand = GitWords.afterGitOptions(words, at + 1);
      if (GitWords.isGit(words.get(at))
          && subcommand < words.size()
          && "push".equals(words.get(subcommand))
          && words.subList(at + 1, subcommand).contains("-c")) {
        return true;
      }
    }
    return false;
  }

  /**
   * The DESTINATION decides: {@code HEAD:dev} and {@code refs/heads/x:refs/heads/dev} both write
   * dev. A push naming no ref at all is refused too, depending as it would on a config jagt did not
   * write.
   */
  private static Optional<String> refuse(
      List<String> arguments, String taskBranch, boolean headIsTheTask) {
    List<String> words = commandWords(arguments);
    List<String> refspecs = refspecs(words);
    if (words.stream().anyMatch(word -> DELETE.matcher(word).matches())
        || refspecs.stream().anyMatch(refspec -> refspec.startsWith(":"))) {
      return Optional.of(
          "jagt refuses deleting a branch from here: the review request of this task is"
              + " built on it.");
    }
    if (refspecs.isEmpty()) {
      return Optional.of(
          "jagt refuses a push that names no branch: push " + taskBranch + " explicitly.");
    }
    if (words.stream().anyMatch(word -> FORCE.matcher(word).matches())
        || refspecs.stream().anyMatch(refspec -> refspec.startsWith("+"))) {
      return Optional.of(
          "jagt refuses a forced push: push " + taskBranch + " under --force-with-lease.");
    }
    return refspecs.stream()
        .filter(refspec -> !writes(refspec, taskBranch, headIsTheTask))
        .findFirst()
        .map(refspec ->
            "jagt refuses this push: "
                + destinationOf(refspec)
                + " is not this task's"
                + " branch. Only "
                + taskBranch
                + " may be pushed from here — a shared branch is written"
                + " by the human's `deploy`.");
  }

  /**
   * A push carries the shell's own words too: a comment ends the command, a redirection is dropped
   * with its target, and a QUOTED word is data, as a branch may be named {@code #123}.
   */
  private static List<String> commandWords(List<String> arguments) {
    List<String> words = new ArrayList<>();
    boolean redirectTarget = false;
    for (String raw : arguments) {
      String argument = unquoted(raw);
      boolean quoted = !argument.equals(raw);
      if (argument.isBlank() || (!quoted && argument.startsWith("#"))) {
        break;
      }
      if (redirectTarget) {
        redirectTarget = false;
      } else if (!quoted && (argument.contains(">") || argument.contains("<"))) {
        redirectTarget = argument.endsWith(">") || argument.endsWith("<");
      } else {
        words.add(argument);
      }
    }
    return words;
  }

  private static List<String> refspecs(List<String> words) {
    List<String> positional = new ArrayList<>();
    boolean valueExpected = false;
    for (String argument : words) {
      if (valueExpected) {
        valueExpected = false;
      } else if (argument.startsWith("-")) {
        valueExpected = PUSH_OPT_ARG.contains(argument);
      } else {
        positional.add(argument);
      }
    }
    // The first positional word is the remote; only what follows it can name a branch.
    return positional.size() < 2 ? List.of() : positional.subList(1, positional.size());
  }

  private static String unquoted(String argument) {
    return OUTER_QUOTES.matcher(argument).replaceAll("");
  }

  private static boolean writes(String refspec, String taskBranch, boolean headIsTheTask) {
    String destination = destinationOf(refspec);
    return destination.equals(taskBranch) || (headIsTheTask && CURRENT_BRANCH.equals(refspec));
  }

  private static String destinationOf(String refspec) {
    String written = refspec.contains(":") ? refspec.substring(refspec.indexOf(':') + 1) : refspec;
    return written.replaceFirst("^\\+", "").replaceFirst("^refs/heads/", "");
  }
}
