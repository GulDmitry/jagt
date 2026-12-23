package dev.jagt.orchestrator.service.gate;

import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.protocol.CommandLine;
import dev.jagt.orchestrator.protocol.CommandLine.Simple;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** What a read's shell may run: a workspace command, one bare GET, or one read-only git line. */
final class ShellReads {

  private static final String SHELL_TOOL = "Bash";
  private static final String CURL = "curl";
  private static final String QUIET = "-sS";
  private static final Set<String> CURL_FLAGS = Set.of(QUIET, "-i");

  private ShellReads() {}

  static Optional<String> given(String tool) {
    return Optional.of("jagt refuses " + tool + " in a read: only the tools it was given may run.");
  }

  static Optional<String> shellRefusal(ReadScope read, String command, Path here) {
    if (read.workspace().isPresent() && workspaceCommand(read.workspace().get(), command)) {
      return Optional.empty();
    }
    if (command.startsWith(CURL + " ") && !read.fetchable().isEmpty()) {
      return curlRefusal(read, command);
    }
    return read.git() ? ReadLine.refusal(read, command, here) : given(SHELL_TOOL);
  }

  /**
   * WebFetch reaches no host without a dot and no plain http, so an environment is read with one
   * bare GET too.
   */
  private static Optional<String> curlRefusal(ReadScope read, String command) {
    List<String> words =
        CommandLine.parse(command) instanceof Simple simple ? simple.words() : List.of();
    List<String> rest = words.isEmpty() ? words : words.subList(1, words.size());
    List<String> urls = rest.stream().filter(word -> !CURL_FLAGS.contains(word)).toList();
    if (urls.size() == 1 && rest.contains(QUIET) && !urls.getFirst().startsWith("-")) {
      return fetchRefusal(read, urls.getFirst());
    }
    return Optional.of(
        "jagt refuses " + command + ": a read runs curl -sS [-i] <url> and nothing more.");
  }

  private static boolean workspaceCommand(CheckerReader.Workspace workspace, String command) {
    return CommandLine.parse(command) instanceof Simple simple
        && workspace.commands().stream()
            .anyMatch(shell -> {
              List<String> prefix = List.of(shell.split(" "));
              return simple.words().size() >= prefix.size()
                  && simple.words().subList(0, prefix.size()).equals(prefix);
            });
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
