package dev.jagt.orchestrator.service.gate;

import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Pattern;

/** What a read's shell may run: a workspace command, one bare GET, or one read-only git line. */
final class ShellReads {

  private static final String SHELL_TOOL = "Bash";
  private static final Pattern SHELL_META = Pattern.compile("[;&|<>`$()\\n\\r\\\\]");

  /**
   * WebFetch reaches no host without a dot and no plain http, so an environment is read with one
   * bare GET too.
   */
  private static final Pattern CURL_GET =
      Pattern.compile(
          "curl(?= .*(?<= )-sS(?: |$))(?: -sS| -i)*" + " ([A-Za-z0-9._:/?#=%-]+)(?: -sS| -i)*");

  private ShellReads() {}

  static Optional<String> given(String tool) {
    return Optional.of("jagt refuses " + tool + " in a read: only the tools it was given may run.");
  }

  static Optional<String> shellRefusal(ReadScope read, String command, Path here) {
    if (read.workspace().isPresent() && workspaceCommand(read.workspace().get(), command)) {
      return Optional.empty();
    }
    if (command.startsWith("curl ") && !read.fetchable().isEmpty()) {
      var get = CURL_GET.matcher(command);
      return get.matches()
          ? fetchRefusal(read, get.group(1))
          : Optional.of(
              "jagt refuses " + command + ": a read runs curl -sS [-i] <url> and nothing more.");
    }
    return read.git() ? GitReadLine.refusal(read, command, here) : given(SHELL_TOOL);
  }

  private static boolean workspaceCommand(CheckerReader.Workspace workspace, String command) {
    return workspace.commands().stream()
        .anyMatch(shell ->
            command.equals(shell)
                || (command.startsWith(shell + " ")
                    && !SHELL_META.matcher(command.substring(shell.length())).find()));
  }

  static Optional<String> fetchRefusal(ReadScope read, String url) {
    boolean listed =
        read.fetchable().stream()
            .anyMatch(environment ->
                url.equals(environment)
                    || (url.startsWith(environment) && continuesPath(url, environment)));
    return listed
        ? Optional.empty()
        : Optional.of(
            "jagt refuses fetching "
                + url
                + ": a read reaches only the environments the role names.");
  }

  private static boolean continuesPath(String url, String environment) {
    return "/?#".indexOf(url.charAt(environment.length())) >= 0 || environment.endsWith("/");
  }
}
