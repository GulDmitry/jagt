package dev.jagt.orchestrator.guard.shell;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * What a statement runs once the words that only wrap it are gone: a variable assignment, {@code
 * sudo}, {@code timeout 5}, {@code env A=b}, a loop's {@code do}. The program is a bare name.
 */
public record Invocation(String program, List<String> args, String heredoc) {

  private static final Pattern ASSIGNMENT =
      Pattern.compile("[A-Za-z_][A-Za-z0-9_]*=.*", Pattern.DOTALL);
  private static final Set<String> WRAPPERS =
      Set.of(
          "sudo",
          "exec",
          "nohup",
          "command",
          "time",
          "then",
          "do",
          "else",
          "elif",
          "if",
          "while",
          "until",
          "!",
          "{",
          "}",
          "gradle-slot",
          "setsid");
  private static final Set<String> SHELLS = Set.of("sh", "bash", "zsh");
  private static final String EVAL = "eval";
  private static final String TIMEOUT = "timeout";
  private static final String ENV = "env";
  private static final Pattern SHELL_OPTION = Pattern.compile("-[a-z]*c[a-z]*");

  public static Invocation of(Statement statement) {
    List<String> words = statement.words();
    int at = 0;
    while (at < words.size()) {
      int next = skipWrapper(words, at);
      if (next == at) {
        break;
      }
      at = next;
    }
    if (at >= words.size()) {
      return new Invocation("", List.of(), statement.heredoc());
    }
    return new Invocation(
        bareName(words.get(at)), words.subList(at + 1, words.size()), statement.heredoc());
  }

  public static String bareName(String word) {
    return word.substring(word.lastIndexOf('/') + 1);
  }

  public boolean isAssignmentOnly() {
    return program.isEmpty();
  }

  /** The text this command hands to a shell. */
  Optional<String> nestedText() {
    if (EVAL.equals(program)) {
      return Optional.of(String.join(" ", args));
    }
    if (!SHELLS.contains(program)) {
      return Optional.empty();
    }
    return IntStream.range(0, args.size())
        .filter(i -> SHELL_OPTION.matcher(args.get(i)).matches())
        .boxed()
        .findFirst()
        .flatMap(option ->
            args.subList(option + 1, args.size()).stream()
                .filter(arg -> !arg.startsWith("-"))
                .findFirst());
  }

  public List<String> operands() {
    return args.stream().filter(arg -> !arg.startsWith("-")).toList();
  }

  private static int skipWrapper(List<String> words, int at) {
    String word = words.get(at);
    String name = bareName(word);
    if (ASSIGNMENT.matcher(word).matches() || WRAPPERS.contains(name)) {
      return at + 1;
    }
    if (TIMEOUT.equals(name)) {
      return skipOptions(words, at + 1, "-k", "-s") + 1;
    }
    if (ENV.equals(name)) {
      return skipEnv(words, at + 1);
    }
    return "nice".equals(name) ? skipOptions(words, at + 1, "-n") : at;
  }

  private static int skipOptions(List<String> words, int from, String... withValue) {
    int at = from;
    while (at < words.size() && words.get(at).startsWith("-")) {
      at += List.of(withValue).contains(words.get(at)) ? 2 : 1;
    }
    return Math.min(at, words.size());
  }

  private static int skipEnv(List<String> words, int from) {
    int at = from;
    while (at < words.size() && (words.get(at).startsWith("-") || words.get(at).contains("="))) {
      at += "-u".equals(words.get(at)) ? 2 : 1;
    }
    return Math.min(at, words.size());
  }
}
