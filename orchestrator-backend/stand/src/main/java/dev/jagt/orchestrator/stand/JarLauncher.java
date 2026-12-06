package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

final class JarLauncher implements JagtProcess.Launcher {

  static final Path JAR =
      Path.of(StandInputs.of("stand.jar", "../build/libs/jagt-run.jar")).toAbsolutePath();

  private final ChildProcesses children = new ChildProcesses();

  static ProcessBuilder command(Path root, int port) {
    String java = ProcessHandle.current().info().command().orElse("java");
    ProcessBuilder builder =
        new ProcessBuilder(
                List.of(
                    java,
                    "-jar",
                    JAR.toString(),
                    "--server.port=" + port,
                    "--orchestrator.terminal=none",
                    "--logging.level.dev.jagt.orchestrator.surface.mcp.McpProtocolService=DEBUG",
                    "--logging.level.dev.jagt.orchestrator.adapter.assistant.HeadlessClaude=DEBUG"))
            .directory(root.toFile())
            .redirectErrorStream(true)
            .redirectOutput(root.resolve("jagt.out").toFile());
    Map<String, String> env = builder.environment();
    List.of("TMUX", "TMUX_PANE", "ORCHESTRATOR_CONFIG_FILE", "ORCHESTRATOR_STATE_FILE", "LOG_FILE")
        .forEach(env::remove);
    env.keySet().removeIf(name -> name.startsWith("CLAUDE"));
    env.put("ORCHESTRATOR_ROOT", root.toString());
    env.put("ORCHESTRATOR_DATA", root.toString());
    env.put("LOG_FILE", root.resolve("jagt-backend.log").toString());
    env.put("TMUX_TMPDIR", root.resolve("tmux").toString());
    Path bin = root.resolve("bin");
    if (Files.isDirectory(bin)) {
      env.put("PATH", bin + File.pathSeparator + env.getOrDefault("PATH", ""));
    }
    return builder;
  }

  @Override
  public Process launch(Path root, int port) throws IOException {
    return children.spawn(command(root, port));
  }

  @Override
  public void close() {
    children.close();
  }
}
