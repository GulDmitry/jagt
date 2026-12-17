package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ComposeProject {

  static final String IMAGE = "jagt-stand";
  static final String NEXT = "jagt-stand-next";

  private static final Path COMPOSE =
      Path.of("src", "stand", "compose", "compose.stand.yml").toAbsolutePath();
  private static final String TMUX = "TMUX_TMPDIR=/tmp/jagt-tmux";

  private final Path root;
  private final StandShell.Runner shell;
  private final Map<String, String> env;
  private String image = IMAGE;

  ComposeProject(Path root, StandShell.Runner shell, Map<String, String> env) {
    this.root = root;
    this.shell = shell;
    this.env = env;
  }

  static int publishedPort(String output) {
    String line = output.lines().map(String::strip).findFirst().orElse("");
    String digits = line.substring(line.lastIndexOf(':') + 1);
    return digits.matches("\\d{1,5}") ? Integer.parseInt(digits) : 0;
  }

  StandShell.Result run(String... args) {
    List<String> command =
        new ArrayList<>(
            List.of(
                "docker",
                "compose",
                "-f",
                COMPOSE.toString(),
                "-p",
                root.getFileName().toString()));
    command.addAll(List.of(args));
    Map<String, String> withImage = new HashMap<>(env);
    withImage.put("JAGT_IMAGE", image);
    withImage.put("JAGT_USER", owner() + ":0");
    return shell.run(root, command, withImage);
  }

  StandShell.Result exec(String... command) {
    List<String> args = new ArrayList<>(List.of("exec", "-T", "-e", TMUX, "jagt"));
    args.addAll(List.of(command));
    return run(args.toArray(String[]::new));
  }

  StandShell.Result tag(String from, String to) {
    return shell.run(root, List.of("docker", "tag", from, to), env);
  }

  void use(String next) {
    image = next;
  }

  // The bind-mounted root stays the runner's: a Linux engine keeps container uids, Docker Desktop
  // hides them.
  private String owner() {
    try {
      return Files.getAttribute(root, "unix:uid").toString();
    } catch (IOException | UnsupportedOperationException unread) {
      throw new StandFailure("cannot read the owner of " + root, unread);
    }
  }
}
