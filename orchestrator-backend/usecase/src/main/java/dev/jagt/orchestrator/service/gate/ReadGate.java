package dev.jagt.orchestrator.service.gate;

import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.util.PatternMatchUtils;

/**
 * What a headless read may call, answered tool by tool: the human's own allow rules cannot widen
 * it. A file tool stays inside the scope's roots, the shell runs one read-only git command or one
 * GET of a named environment, and any other tool must be named.
 */
public final class ReadGate {

  private static final String GLOB = "Glob";
  private static final Set<String> FILE_TOOLS = Set.of("Read", "Grep", GLOB);
  private static final String SHELL_TOOL = "Bash";
  private static final String WEB_TOOL = "WebFetch";
  private static final Set<String> WRITE_TOOLS = Set.of("Write", "Edit");

  private ReadGate() {}

  /** Why the call is refused, or empty when it may go on to the CLI's own permission rules. */
  public static Optional<String> refusal(
      ReadScope read, String tool, Map<String, Object> input, @Nullable String cwd) {
    Map<String, Object> arguments = input == null ? Map.of() : input;
    if (read.navigating().contains(tool) || read.looking().contains(tool)) {
      return browserRefusal(read, tool, arguments);
    }
    List<String> allowing = read.tools().stream().filter(named -> names(named, tool)).toList();
    if (allowing.contains(tool)
        || (!allowing.isEmpty() && read.writes().stream().noneMatch(write -> names(write, tool)))) {
      return Optional.empty();
    }
    Path here =
        cwd == null || cwd.isBlank()
            ? read.roots().stream().findFirst().orElse(Path.of("/"))
            : Path.of(cwd);
    return unlisted(read, tool, arguments, here);
  }

  private static Optional<String> unlisted(
      ReadScope read, String tool, Map<String, Object> arguments, Path here) {
    if (FILE_TOOLS.contains(tool)) {
      return ReadPaths.fileRefusal(read, arguments, here, GLOB.equals(tool));
    }
    if (SHELL_TOOL.equals(tool)) {
      String command = String.valueOf(arguments.getOrDefault("command", ""));
      return ShellReads.shellRefusal(read, command, here);
    }
    if (WEB_TOOL.equals(tool) && !read.fetchable().isEmpty()) {
      return ShellReads.fetchRefusal(read, String.valueOf(arguments.getOrDefault("url", "")));
    }
    if (WRITE_TOOLS.contains(tool) && read.workspace().isPresent()) {
      return writeRefusal(read.workspace().get(), arguments, here);
    }
    return ShellReads.given(tool);
  }

  private static Optional<String> writeRefusal(
      CheckerReader.Workspace workspace, Map<String, Object> arguments, Path here) {
    String path = String.valueOf(arguments.getOrDefault("file_path", ""));
    boolean inside =
        !path.isEmpty()
            && !path.startsWith("~")
            && ReadPaths.real(here.resolve(path)).startsWith(ReadPaths.real(workspace.root()));
    return inside
        ? Optional.empty()
        : Optional.of("jagt refuses writing " + path + ": a read writes only its workspace.");
  }

  /** A navigation goes to a listed environment alone; a look writes no file. */
  private static Optional<String> browserRefusal(
      ReadScope read, String tool, Map<String, Object> arguments) {
    if (read.navigating().contains(tool)) {
      return ShellReads.fetchRefusal(read, String.valueOf(arguments.getOrDefault("url", "")));
    }
    return arguments.keySet().stream()
            .anyMatch(key -> key.toLowerCase(Locale.ROOT).contains("file"))
        ? Optional.of("jagt refuses " + tool + " writing a file: a read writes nothing.")
        : Optional.empty();
  }

  /** A bare server names none of its tools. */
  private static boolean names(String named, String tool) {
    return PatternMatchUtils.simpleMatch(named, tool);
  }
}
