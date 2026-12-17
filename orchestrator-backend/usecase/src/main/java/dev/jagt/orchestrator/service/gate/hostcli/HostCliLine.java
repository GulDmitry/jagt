package dev.jagt.orchestrator.service.gate.hostcli;

import dev.jagt.orchestrator.port.codehost.CodeHostCommands;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A code host's CLI runs only as a read, however it is placed; a quoted span is data unless a shell
 * runs it.
 */
public final class HostCliLine {

  private static final java.util.function.Predicate<String> SHOWS_A_TOKEN =
      Pattern.compile("-t|--show-token").asMatchPredicate();
  private static final Pattern GLUED_REPO = Pattern.compile("-R.+|--(repo|hostname)=.+");
  private static final Set<String> SHELLS =
      Set.of(
          "sh", "bash", "zsh", "dash", "ksh", "mksh", "csh", "tcsh", "fish", "watch", "ssh", "su",
          "sudo", "flock", "script");

  private final Pattern hostCli;
  private final Map<String, Set<String>> hostReads = new TreeMap<>();
  private final Set<String> groups = new HashSet<>(HostCliWords.REPO_FLAGS);
  private final List<String> commands;

  public HostCliLine(List<CodeHostCommands> hosts) {
    commands = hosts.stream().map(CodeHostCommands::command).sorted().toList();
    hostCli =
        Pattern.compile("(\\S*/)?(" + String.join("|", commands) + ")", Pattern.CASE_INSENSITIVE);
    hosts.forEach(host -> {
      groups.addAll(host.groups());
      host.reads().forEach((group, verbs) -> hostReads.merge(group, verbs, HostCliLine::union));
    });
  }

  /** The CLIs' words, sorted. */
  public List<String> commands() {
    return commands;
  }

  private static Set<String> union(Set<String> left, Set<String> right) {
    Set<String> both = new HashSet<>(left);
    both.addAll(right);
    return both;
  }

  /** What a host CLI may run, as the refusal names it. */
  public String readsAllowed() {
    return new TreeMap<>(hostReads)
        .entrySet().stream()
            .map(read -> read.getKey() + " " + String.join("/", new TreeSet<>(read.getValue())))
            .collect(Collectors.joining(", ", "", ", api GET"));
  }

  public boolean writes(String segment) {
    List<String> words = LineWords.of(segment);
    int command = HostCliWords.commandPosition(words);
    for (int at = 0; at < words.size(); at++) {
      if (callsWrite(words, at, command) || runsLines(words, at)) {
        return true;
      }
    }
    return false;
  }

  private boolean callsWrite(List<String> words, int at, int command) {
    String next = at + 1 < words.size() ? words.get(at + 1) : "";
    boolean glued = GLUED_REPO.matcher(next).matches();
    boolean called =
        hostCli.matcher(words.get(at)).matches() && namesTarget(at, command, next, glued);
    return called && !reads(words, HostCliWords.readsFrom(at, next, glued));
  }

  private boolean namesTarget(int at, int command, String next, boolean glued) {
    return at == command || groups.contains(next) || glued || next.contains("{");
  }

  /**
   * A shell, {@code eval} and {@code env -S} may run a later quoted span as a line, so each one
   * holding a space is judged as one; a bare word is already judged where it stands.
   */
  private boolean runsLines(List<String> words, int at) {
    String word = words.get(at).replaceFirst(".*/", "");
    return (SHELLS.contains(word) || "eval".equals(word) || "env".equals(word))
        && words.subList(at + 1, words.size()).stream()
            .map(later -> later.replaceFirst("^(-S|--split-string=)", ""))
            .filter(later -> later.chars().anyMatch(Character::isWhitespace))
            .anyMatch(this::writesLine);
  }

  private boolean writesLine(String line) {
    return Arrays.stream(line.split("[;&|\\n]+")).anyMatch(this::writes);
  }

  private boolean reads(List<String> words, int from) {
    String command = from < words.size() ? words.get(from) : "";
    return "api".equals(command)
        ? HostCliWords.readsApi(words, from)
        : readsGroup(words, from, command);
  }

  private boolean readsGroup(List<String> words, int from, String command) {
    return from + 1 < words.size()
        && hostReads.getOrDefault(command, Set.of()).contains(words.get(from + 1))
        && words.subList(from + 2, words.size()).stream().noneMatch(SHOWS_A_TOKEN);
  }
}
