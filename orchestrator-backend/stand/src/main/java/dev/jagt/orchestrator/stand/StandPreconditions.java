package dev.jagt.orchestrator.stand;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import org.opentest4j.TestAbortedException;

public final class StandPreconditions {

  static final List<String> CREDENTIALS = List.of("CLAUDE_CODE_OAUTH_TOKEN", "ANTHROPIC_API_KEY");

  private final String engine;
  private final StandTopology topology;
  private final Predicate<String> runs;
  private final Function<String, @Nullable String> environment;
  private final Map<String, StandEngine.Launch> launchers;

  StandPreconditions(
      String engine,
      StandTopology topology,
      Predicate<String> runs,
      Function<String, @Nullable String> environment,
      Map<String, StandEngine.Launch> launchers) {
    this.engine = engine;
    this.topology = topology;
    this.runs = runs;
    this.environment = environment;
    this.launchers = launchers;
  }

  static boolean toolRuns(String tool) {
    List<String> probe =
        "docker".equals(tool)
            ? List.of("docker", "info")
            : List.of("sh", "-c", "command -v " + tool);
    return StandShell.run(Path.of("."), probe).exit() == 0;
  }

  public void needsHost(String scenario) {
    if (!StandEngine.HOST.equals(engine)) {
      throw new TestAbortedException(
          scenario + " runs a fake gh beside jagt, which only the host engine has; -Pengine=host");
    }
  }

  public void ready() {
    if (!launchers.containsKey(engine)) {
      throw new StandFailure(
          "unknown stand.engine "
              + engine
              + ": "
              + StandEngine.HOST
              + ", "
              + StandEngine.COMPOSE
              + " or "
              + StandEngine.KIND);
    }
    for (String tool : tools()) {
      if (!runs.test(tool)) {
        throw new TestAbortedException(
            tool
                + " is absent on this machine, so the stand run is skipped;"
                + " -Pengine=host runs it on the host");
      }
    }
  }

  public void needsRoot(String scenario) {
    if (!topology.sharesRoot()) {
      throw new TestAbortedException(
          scenario
              + " reads the run's root, which the "
              + engine
              + " engine does not share; -Pengine=compose or host runs it");
    }
  }

  public void needsCredential() {
    if (topology.image() && CREDENTIALS.stream().allMatch(key -> environment.apply(key) == null)) {
      throw new StandFailure(
          "the image has no Claude login: export "
              + String.join(" or ", CREDENTIALS)
              + " in the shell that runs the stand");
    }
  }

  private List<String> tools() {
    return switch (engine) {
      case StandEngine.COMPOSE -> List.of("docker");
      case StandEngine.KIND -> List.of("docker", "kind", "kubectl");
      default -> List.of();
    };
  }
}
