package dev.jagt.orchestrator.adapter.worktree.compose;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    prefix = "orchestrator",
    name = "containers",
    havingValue = "docker-compose",
    matchIfMissing = true)
@Slf4j
public class DockerComposeContainers implements WorktreeContainers {

  private final ComposeStacks stacks;

  public DockerComposeContainers(Processes processRunner) {
    stacks = new ComposeStacks(processRunner);
  }

  @Override
  public Map<String, String> environment(Path worktree) {
    return Map.of("COMPOSE_PROJECT_NAME", ComposeProjects.name(worktree));
  }

  @Override
  public Optional<Path> installCommands(Path worktree) {
    try {
      return Optional.of(ComposeShims.install(worktree));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("compose shims not written")
          .addKeyValue("path", worktree)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "stacks named after the session's first worktree")
          .log();
      return Optional.empty();
    }
  }

  @Override
  public void writeStackName(Path worktree) {
    try {
      ComposeShims.writeStackName(worktree, ComposeProjects.name(worktree));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("compose stack name not written")
          .addKeyValue("path", worktree)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "stacks named after the session's first worktree")
          .log();
    }
  }

  @Override
  public void stop(Path worktree) {
    stacks.remove(worktree);
  }

  @Override
  public void suspend(Path worktree) {
    stacks.suspend(worktree);
  }

  @Override
  public Optional<String> startCommand() {
    return Optional.of("docker compose up -d --wait");
  }

  @Override
  public boolean starts(List<String> words) {
    return composes(words, "up");
  }

  @Override
  public boolean enters(List<String> words) {
    return composes(words, "exec");
  }

  @Override
  public boolean runtimeDown(String output) {
    return output.toLowerCase(Locale.ROOT).contains("cannot connect to the docker daemon");
  }

  private static boolean composes(List<String> words, String subcommand) {
    int compose = Math.max(words.indexOf("compose"), words.indexOf("docker-compose"));
    return compose >= 0 && words.subList(compose + 1, words.size()).contains(subcommand);
  }
}
