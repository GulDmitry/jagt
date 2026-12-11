package dev.jagt.orchestrator.config.role;

import dev.jagt.orchestrator.flow.role.RolePointKind;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Compiles a {@code roles/<id>/role.yml} into a {@link RoleDefinition}; every word it holds is from
 * a closed vocabulary.
 */
public final class RoleDefinitions {

  private static final Set<String> TRIGGERS =
      Set.of("deployed", "pipelines-green", "environment-named");
  private static final Set<String> ONCE_PER = Set.of("deploy");
  private static final Set<String> OUTCOMES =
      Set.of("round", "question", "wait", "dispute", "stop", "label");

  private static final Set<String> POINT_KINDS =
      Arrays.stream(RolePointKind.values()).map(RolePointKind::id).collect(Collectors.toSet());

  private RoleDefinitions() {}

  public static RoleDefinition fromFile(Path file) {
    return fromFiles(List.of(file));
  }

  /**
   * Each file over the one before it: a mapping merges key by key, nested ones too; any other value
   * replaces.
   */
  public static RoleDefinition fromFiles(List<Path> bottomFirst) {
    return compile(tree(bottomFirst));
  }

  static @Nullable Object tree(List<Path> bottomFirst) {
    @Nullable Object tree = null;
    for (Path file : bottomFirst) {
      try {
        tree = over(tree, load(Files.readString(file)));
      } catch (IOException unread) {
        throw new UncheckedIOException("cannot read " + file, unread);
      }
    }
    return tree;
  }

  public static RoleDefinition compile(String yaml) {
    return compile(load(yaml));
  }

  private static RoleDefinition compile(@Nullable Object tree) {
    if (!(tree instanceof Map<?, ?> document)) {
      throw new RoleInvalid(
          "a role.yml is a mapping of id, name, trigger, outcomes, tools, answer and decline");
    }
    String id = RoleFields.text(document, "id");
    List<String> outcomes = RoleFields.words(document, "outcomes", OUTCOMES);
    List<String> trigger = RoleFields.words(document, "trigger", TRIGGERS);
    List<String> readSteps = RoleFields.strings(document, "readSteps");
    boolean jobs = Boolean.TRUE.equals(document.get("jobs"));
    requireReadable(id, outcomes, trigger, jobs, readSteps);
    return new RoleDefinition(
        id,
        RoleFields.text(document, "name"),
        RoleFields.text(document, "model"),
        new RoleDefinition.Trigger(trigger, RoleFields.word(document, "oncePer", ONCE_PER)),
        new RoleDefinition.Replies(
            outcomes, RoleSchemas.of(document, "answer"), RoleSchemas.of(document, "decline")),
        tools(RoleFields.map(document, "tools")),
        new RoleDefinition.Checking(jobs, readSteps),
        RoleFields.words(document, "points", POINT_KINDS));
  }

  private static void requireReadable(
      String id,
      List<String> outcomes,
      List<String> trigger,
      boolean jobs,
      List<String> readSteps) {
    if (outcomes.isEmpty()) {
      throw new RoleInvalid(id + ": its read has no exit, for no outcome ends it");
    }
    if (!trigger.contains("deployed")) {
      throw new RoleInvalid(
          id + ": its trigger names deployed, or a check would open before the change is live");
    }
    if (jobs && readSteps.isEmpty()) {
      throw new RoleInvalid(
          id + ": jobs: true names no readSteps, so its jobs have no step to read");
    }
  }

  private static Object load(String yaml) {
    return new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml);
  }

  private static @Nullable Object over(@Nullable Object base, @Nullable Object top) {
    if (base instanceof Map<?, ?> under && top instanceof Map<?, ?> above) {
      Map<Object, Object> merged = new LinkedHashMap<>(under);
      above.forEach((key, value) -> merged.put(key, over(under.get(key), value)));
      return merged;
    }
    return top == null ? base : top;
  }

  private static RoleDefinition.Tools tools(Map<?, ?> tools) {
    List<String> old = Stream.of("cli", "allow", "refuse").filter(tools::containsKey).toList();
    if (!old.isEmpty()) {
      throw new RoleInvalid(
          "tools."
              + String.join(", tools.", old)
              + " is no longer read: a role names its tools as "
              + "tools.shell, tools.refuseShell and tools.refuseRead, command and path globs");
    }
    return new RoleDefinition.Tools(
        RoleFields.strings(tools, "shell"),
        RoleFields.strings(tools, "refuseShell"),
        RoleFields.strings(tools, "refuseRead"),
        Boolean.TRUE.equals(tools.get("git")),
        "environments".equals(tools.get("fetch")),
        RoleFields.strings(tools, "mcp"));
  }
}
