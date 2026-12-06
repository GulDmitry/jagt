package dev.jagt.orchestrator.stand;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

public final class StandEngine {

  public static final String HOST = "host";
  public static final String COMPOSE = "compose";
  public static final String KIND = "kind";

  private final String engine;
  private final Function<String, @Nullable String> environment;
  private final Map<String, Launch> launchers;
  private final StandTopology topology;
  private final StandPreconditions preconditions;

  public StandEngine(
      String engine,
      Predicate<String> runs,
      Function<String, @Nullable String> environment,
      Map<String, Launch> launchers) {
    this.engine = engine;
    this.environment = environment;
    this.launchers = launchers;
    this.topology = new StandTopology(engine);
    this.preconditions = new StandPreconditions(engine, topology, runs, environment, launchers);
  }

  public static StandEngine configured(StandConsole console) {
    return new StandEngine(
        StandInputs.of("stand.engine", COMPOSE),
        StandPreconditions::toolRuns,
        System::getenv,
        Map.of(
            HOST,
            (root, port, password, _) ->
                JagtProcess.start(
                    root, port, new StandBoard("http://127.0.0.1:" + port, password), console),
            COMPOSE,
            (root, port, password, env) ->
                JagtContainer.start(
                    root, port, new StandBoard("http://127.0.0.1:" + port, password), env),
            KIND,
            (root, port, password, env) ->
                KindEngine.start(
                    root,
                    port,
                    new StandBoard("http://127.0.0.1:" + port, password),
                    env,
                    console)));
  }

  public StandTopology topology() {
    return topology;
  }

  public StandPreconditions preconditions() {
    return preconditions;
  }

  public JagtEngine start(Path root, int port, String password) {
    preconditions.ready();
    Map<String, String> env = new HashMap<>();
    if (port > 0) {
      env.put("JAGT_PORT", Integer.toString(port));
    }
    env.put("JAGT_STAND_ROOT", root.toString());
    for (String key : StandPreconditions.CREDENTIALS) {
      Optional.ofNullable(environment.apply(key)).ifPresent(value -> env.put(key, value));
    }
    return Objects.requireNonNull(launchers.get(engine)).start(root, port, password, env);
  }

  @FunctionalInterface
  public interface Launch {
    JagtEngine start(Path root, int port, String password, Map<String, String> env);
  }
}
