package dev.jagt.orchestrator.protocol.plan;

import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.task.plan.Probe;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The acceptance probes a plan declares, in a fenced {@code probes} block, one per line: {@code
 * command [repo=<project>] [exit=<n>] <argv…>}, {@code ref <ref>} or {@code artifact <path>}.
 */
public final class PlanProbes {

  public static final int MAX = 10;

  private static final String OPEN = "```probes";
  private static final String CLOSE = "```";
  private static final String FIELD = "plan.md probes";

  /** A command runs as argv with no shell, so none of these could mean what it says. */
  private static final Pattern SHELL = Pattern.compile("[|;&<>$`\\\\]");

  private static final Pattern OPTION = Pattern.compile("(repo|exit)=(.*)");
  private static final Pattern BRACKETED = Pattern.compile("\\[((?:repo|exit)=[^\\]]*)\\]");
  private static final Pattern EXIT = Pattern.compile("\\d{1,3}");
  private static final Pattern REPO = Pattern.compile("[^/\\s]+");
  private static final Pattern WORD = Pattern.compile("'([^']*)'|\"([^\"]*)\"|(\\S+)");

  private PlanProbes() {}

  public static Read of(String plan) {
    List<Probe> probes = new ArrayList<>();
    List<Violation> violations = new ArrayList<>();
    PlanSection block = PlanSection.fenced(OPEN, CLOSE, plan);
    for (String line : block.lines()) {
      if (!line.isEmpty()) {
        probe(line).ifPresentOrElse(probes::add, () -> violations.add(refusal(line)));
      }
    }
    if (!block.closed()) {
      violations.add(new Violation(FIELD, "close the ```probes block with ```"));
    }
    if (probes.size() > MAX) {
      violations.add(new Violation(FIELD, "at most " + MAX + " probes, not " + probes.size()));
    }
    violations.addAll(execWithoutUp(probes));
    return new Read(List.copyOf(probes), List.copyOf(violations));
  }

  private static Violation refusal(String line) {
    return unbracketed(line)
        .map(fixed ->
            new Violation(
                FIELD,
                "`" + line + "` writes an option in brackets; write `" + fixed + "` instead"))
        .orElseGet(() ->
            new Violation(
                FIELD,
                "`"
                    + line
                    + "` is none of `command [repo=<project>] [exit=<n>] <argv…>`, `ref"
                    + " <ref>`, `artifact <relative path>`; a command runs with no"
                    + " shell, so no | ; & < > $ ` or \\"));
  }

  /** The command line with the brackets off its leading options, empty when none had any. */
  private static Optional<String> unbracketed(String line) {
    List<String> words = List.of(line.strip().split("\\s+"));
    if (words.size() < 3 || !"command".equalsIgnoreCase(words.getFirst())) {
      return Optional.empty();
    }
    List<String> fixed = new ArrayList<>(List.of(words.getFirst()));
    boolean bracketed = false;
    int at = 1;
    for (; at < words.size(); at++) {
      Matcher word = BRACKETED.matcher(words.get(at));
      if (word.matches()) {
        bracketed = true;
        fixed.add(word.group(1));
      } else if (OPTION.matcher(words.get(at)).matches()) {
        fixed.add(words.get(at));
      } else {
        break;
      }
    }
    fixed.addAll(words.subList(at, words.size()));
    return bracketed ? Optional.of(String.join(" ", fixed)) : Optional.empty();
  }

  private static List<Violation> execWithoutUp(List<Probe> probes) {
    List<Violation> violations = new ArrayList<>();
    for (int at = 0; at < probes.size(); at++) {
      Probe probe = probes.get(at);
      boolean started =
          probes.subList(0, at).stream()
              .anyMatch(earlier ->
                  Objects.equals(earlier.repo(), probe.repo()) && composes(earlier, "up"));
      if (composes(probe, "exec") && !started) {
        violations.add(
            new Violation(
                FIELD,
                "`"
                    + probe
                    + "` execs into a compose service no earlier probe started; probes run one by"
                    + " one with no shell, so list `command"
                    + (probe.repo() == null ? "" : " repo=" + probe.repo())
                    + " docker compose up -d --wait` before it"));
      }
    }
    return violations;
  }

  private static boolean composes(Probe probe, String subcommand) {
    if (probe.kind() != Probe.Kind.COMMAND) {
      return false;
    }
    List<String> words = probe.words();
    int compose = Math.max(words.indexOf("compose"), words.indexOf("docker-compose"));
    return compose >= 0 && words.subList(compose + 1, words.size()).contains(subcommand);
  }

  private static Optional<Probe> probe(String line) {
    if (SHELL.matcher(line).find()) {
      return Optional.empty();
    }
    Optional<List<String>> split = words(line);
    if (split.isEmpty() || split.get().size() < 2) {
      return Optional.empty();
    }
    List<String> words = split.get();
    String rest = words.get(1);
    return switch (words.getFirst().toLowerCase(Locale.ROOT)) {
      case "command" -> command(words.subList(1, words.size()));
      case "ref" -> single(Probe.Kind.REF, words, !rest.startsWith("-"));
      case "artifact" -> single(Probe.Kind.ARTIFACT, words, inside(rest));
      case null, default -> Optional.empty();
    };
  }

  private static Optional<Probe> single(Probe.Kind kind, List<String> words, boolean accepted) {
    return words.size() == 2 && accepted
        ? Optional.of(Probe.specified(kind, List.of(words.get(1)), 0))
        : Optional.empty();
  }

  private static Optional<Probe> command(List<String> words) {
    Map<String, String> options = new HashMap<>();
    Matcher option = OPTION.matcher("");
    int at = 0;
    int given = 0;
    while (at < words.size() && option.reset(words.get(at)).matches()) {
      options.put(option.group(1), option.group(2));
      given++;
      at++;
    }
    String repo = options.get("repo");
    String exit = options.getOrDefault("exit", "0");
    boolean exitFits = EXIT.matcher(exit).matches() && Integer.parseInt(exit) <= 255;
    boolean repoFits = repo == null || REPO.matcher(repo).matches();
    boolean program = at < words.size() && !BRACKETED.matcher(words.get(at)).matches();
    boolean valid = program && given == options.size() && exitFits && repoFits;
    return valid
        ? Optional.of(
            Probe.specified(
                Probe.Kind.COMMAND, repo, words.subList(at, words.size()), Integer.parseInt(exit)))
        : Optional.empty();
  }

  /** Quotes group words and nothing else; an unclosed one is no line. */
  private static Optional<List<String>> words(String line) {
    if (line.chars().filter(c -> c == '\'').count() % 2 != 0
        || line.chars().filter(c -> c == '"').count() % 2 != 0) {
      return Optional.empty();
    }
    List<String> words = new ArrayList<>();
    Matcher word = WORD.matcher(line);
    while (word.find()) {
      words.add(
          word.group(1) != null
              ? word.group(1)
              : word.group(2) != null ? word.group(2) : word.group(3));
    }
    return Optional.of(words);
  }

  private static boolean inside(String path) {
    return !path.startsWith("/")
        && !path.startsWith("~")
        && List.of(path.split("/")).stream().noneMatch(".."::equals);
  }

  public record Read(List<Probe> probes, List<Violation> violations) {}
}
