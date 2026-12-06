package dev.jagt.orchestrator.service.gate.hostcli;

import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Where a host CLI stands among a line's words and whether its {@code api} options only read. */
final class HostCliWords {

  static final Set<String> REPO_FLAGS = Set.of("-R", "--repo", "--hostname");

  private static final Pattern HOST_METHOD = Pattern.compile("(-X|--method=?)(.*)");

  /**
   * The only options an {@code api} read may carry; anything else, a body or a bundle, makes it a
   * write.
   */
  private static final Set<String> API_READ_FLAGS =
      Set.of(
          "--paginate",
          "--slurp",
          "-i",
          "--include",
          "--silent",
          "--verbose",
          "-q",
          "--jq",
          "-t",
          "--template",
          "-H",
          "--header",
          "--hostname",
          "--cache");

  private static final Pattern METHOD_OVERRIDE = Pattern.compile("(?i)\\s*x-http-method");
  private static final Set<String> API_READ_VALUED =
      Set.of("-q", "--jq", "-t", "--template", "-H", "--header", "--hostname", "--cache");
  private static final Pattern ASSIGNMENT = Pattern.compile("[A-Za-z_]\\w*=.*");
  private static final Set<String> WRAPPERS = Set.of("env", "command", "exec", "xargs");
  private static final Set<String> WRAPPER_OPT_ARG =
      Set.of("-u", "-C", "-S", "-a", "-n", "-I", "-L", "-P", "-s", "-d", "-E");
  private static final int WRITE = -1;

  private HostCliWords() {}

  static int readsFrom(int at, String next, boolean glued) {
    if (REPO_FLAGS.contains(next)) {
      return at + 3;
    }
    return glued ? at + 2 : at + 1;
  }

  static int commandPosition(List<String> words) {
    int at = 0;
    while (at < words.size()) {
      if (ASSIGNMENT.matcher(words.get(at)).matches()) {
        at++;
      } else if (WRAPPERS.contains(words.get(at).replaceFirst(".*/", ""))) {
        at = afterWrapperOptions(words, at + 1);
      } else {
        break;
      }
    }
    return at;
  }

  private static int afterWrapperOptions(List<String> words, int from) {
    int at = from;
    while (at < words.size() && words.get(at).startsWith("-")) {
      at += WRAPPER_OPT_ARG.contains(words.get(at)) ? 2 : 1;
    }
    return at;
  }

  static boolean readsApi(List<String> words, int start) {
    int at = start;
    while (at < words.size()) {
      int end = words.get(at).startsWith("-") ? apiOptionEnd(words, at) : at;
      if (end == WRITE) {
        return false;
      }
      at = end + 1;
    }
    return true;
  }

  /**
   * The index of the last word the read option at {@code at} consumed, or {@code WRITE} when it
   * makes a write.
   */
  private static int apiOptionEnd(List<String> words, int at) {
    String word = words.get(at);
    Matcher method = HOST_METHOD.matcher(word);
    if (method.matches()) {
      boolean detached = method.group(2).isEmpty() && at + 1 < words.size();
      String named = detached ? words.get(at + 1) : method.group(2);
      return "GET".equalsIgnoreCase(named) ? at : WRITE;
    }
    if (API_READ_VALUED.contains(word)) {
      boolean overridden =
          at + 1 < words.size() && METHOD_OVERRIDE.matcher(words.get(at + 1)).lookingAt();
      return overridden ? WRITE : at + 1;
    }
    return API_READ_FLAGS.contains(word.replaceFirst("=.*", "")) ? at : WRITE;
  }
}
