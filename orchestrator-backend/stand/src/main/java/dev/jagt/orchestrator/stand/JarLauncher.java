package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.adapter.host.StartEnvironment;
import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class JarLauncher implements JagtProcess.Launcher {

  static final Path JAR =
      Path.of(StandInputs.of("stand.jar", "../build/libs/jagt-run.jar")).toAbsolutePath();

  private final ChildProcesses children = new ChildProcesses();

  static ProcessBuilder command(Path root, int port) {
    String java = ProcessHandle.current().info().command().orElse("java");
    StartEnvironment environment =
        StartEnvironment.defaults()
            .withWorkingDir(root)
            .without(
                "TMUX", "ORCHESTRATOR_CONFIG_FILE", "ORCHESTRATOR_STATE_FILE", "LOG_FILE", "CLAUDE")
            .with("ORCHESTRATOR_ROOT", root.toString())
            .with("ORCHESTRATOR_DATA", root.toString())
            .with("LOG_FILE", root.resolve("jagt-backend.log").toString())
            .with("TMUX_TMPDIR", root.resolve("tmux").toString());
    Path bin = root.resolve("bin");
    if (Files.isDirectory(bin)) {
      String inherited = new SystemHost().env("PATH").orElse("");
      environment = environment.with("PATH", bin + File.pathSeparator + inherited);
    }
    return environment
        .builder(
            List.of(
                java,
                "-jar",
                JAR.toString(),
                "--server.port=" + port,
                "--orchestrator.terminal=none",
                "--logging.level.dev.jagt.orchestrator.surface.mcp.McpProtocolService=DEBUG",
                "--logging.level.dev.jagt.orchestrator.adapter.assistant.HeadlessClaude=DEBUG"))
        .redirectErrorStream(true)
        .redirectOutput(root.resolve("jagt.out").toFile());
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
