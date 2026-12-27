package dev.jagt.orchestrator.service.gate.git;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** A shell line's git words: where a command ends, which subcommand a git call runs. */
public final class GitWords {

  /** An {@code &} beside a redirection ({@code 2>&1}, {@code &>}) separates nothing. */
  public static final Pattern SEPARATORS =
      Pattern.compile("&&|\\|\\||;|\\n|\\||(?<![<>])&(?!>)|\\(|\\)|`|\\$\\(");

  public static final Pattern QUOTING = Pattern.compile("[\\\\'\"]");
  static final Pattern WHITESPACE = Pattern.compile("\\s+");
  private static final Pattern GIT = Pattern.compile("(\\S*/)?git");
  private static final List<String> GIT_OPT_ARG =
      List.of("-C", "-c", "--git-dir", "--work-tree", "--namespace", "--exec-path", "--config-env");

  private GitWords() {}

  /**
   * The words after {@code git <subcommand>} in one command, or nothing where that command is not
   * it. git's own options sit BEFORE the subcommand ({@code git -C <dir> push …}).
   */
  public static Optional<List<String>> subcommandIn(String segment, String subcommandName) {
    List<String> words = List.of(WHITESPACE.split(segment.trim()));
    for (int at = 0; at < words.size(); at++) {
      if (!isGit(bare(words.get(at)))) {
        continue;
      }
      int subcommand = afterGitOptions(words, at + 1);
      if (subcommand < words.size() && subcommandName.equals(bare(words.get(subcommand)))) {
        return Optional.of(words.subList(subcommand + 1, words.size()));
      }
    }
    return Optional.empty();
  }

  static boolean isGit(String word) {
    return GIT.matcher(word).matches();
  }

  static int afterGitOptions(List<String> words, int from) {
    int at = from;
    while (at < words.size() && bare(words.get(at)).startsWith("-")) {
      at += GIT_OPT_ARG.contains(bare(words.get(at))) ? 2 : 1;
    }
    return at;
  }

  /**
   * The shell reads {@code \\git}, {@code g'i't} and {@code "push"} as the bare word; an unclosed
   * quote opens data.
   */
  public static String bare(String word) {
    boolean closed =
        word.chars().filter(c -> c == '\'').count() % 2 == 0
            && word.chars().filter(c -> c == '"').count() % 2 == 0;
    return closed ? QUOTING.matcher(word).replaceAll("") : word;
  }
}
