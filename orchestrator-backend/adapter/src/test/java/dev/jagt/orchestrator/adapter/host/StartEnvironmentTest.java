package dev.jagt.orchestrator.adapter.host;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StartEnvironmentTest {

  @TempDir private Path dir;

  @Test
  @Tag("scenario:runtime/a-command-runs-in-a-worktree")
  void childSeesItsWorkingDirectoryAsPwd() throws IOException {
    ProcessBuilder builder =
        StartEnvironment.defaults().withWorkingDir(dir).builder(List.of("printenv", "PWD"));

    try (ChildProcesses children = new ChildProcesses()) {
      String seen =
          new String(children.spawn(builder).getInputStream().readAllBytes(), UTF_8).strip();

      assertThat(seen).isEqualTo(dir.toAbsolutePath().toString());
    }
  }

  @Test
  void childSeesTheVariableOverridingTheInheritedOne() throws IOException {
    ProcessBuilder builder =
        StartEnvironment.defaults().with("HOME", "/jagt-home").builder(List.of("printenv", "HOME"));

    try (ChildProcesses children = new ChildProcesses()) {
      String seen =
          new String(children.spawn(builder).getInputStream().readAllBytes(), UTF_8).strip();

      assertThat(seen).isEqualTo("/jagt-home");
    }
  }

  @Test
  void childInheritsNoVariableTheStartDrops() throws IOException {
    ProcessBuilder builder =
        StartEnvironment.defaults()
            .without("HOM")
            .builder(List.of("sh", "-c", "echo \"home=${HOME-unset}\""));

    try (ChildProcesses children = new ChildProcesses()) {
      String seen =
          new String(children.spawn(builder).getInputStream().readAllBytes(), UTF_8).strip();

      assertThat(seen).isEqualTo("home=unset");
    }
  }

  @Test
  @Tag("scenario:runtime/a-start-drops-and-adds-variables")
  void childSeesTheVariableTheStartAddsAfterDroppingItsName() throws IOException {
    ProcessBuilder builder =
        StartEnvironment.defaults()
            .without("HOM")
            .with(Map.of("HOME", "/added"))
            .builder(List.of("printenv", "HOME"));

    try (ChildProcesses children = new ChildProcesses()) {
      String seen =
          new String(children.spawn(builder).getInputStream().readAllBytes(), UTF_8).strip();

      assertThat(seen).isEqualTo("/added");
    }
  }

  @Test
  @Tag("scenario:runtime/a-command-runs-in-a-worktree")
  void childSeesItsPwdTmpdirAndComposeProject() throws IOException {
    ProcessBuilder builder =
        StartEnvironment.defaults()
            .withWorkingDir(dir)
            .with(Map.of("TMPDIR", "/jagt-tmp", "COMPOSE_PROJECT_NAME", "abc-42"))
            .builder(List.of("sh", "-c", "echo \"$PWD $TMPDIR $COMPOSE_PROJECT_NAME\""));

    try (ChildProcesses children = new ChildProcesses()) {
      String seen =
          new String(children.spawn(builder).getInputStream().readAllBytes(), UTF_8).strip();

      assertThat(seen).isEqualTo(dir.toAbsolutePath() + " /jagt-tmp abc-42");
    }
  }
}
