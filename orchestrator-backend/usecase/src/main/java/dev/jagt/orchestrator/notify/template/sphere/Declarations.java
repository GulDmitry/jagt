package dev.jagt.orchestrator.notify.template.sphere;

import dev.jagt.orchestrator.task.TaskState;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/** The one catalogue of placeholders, each declared once with its name, sphere and read. */
public final class Declarations {

  private final Map<String, Declared> declared = new LinkedHashMap<>();

  Declarations() {}

  /** A placeholder whose read is empty where its source cannot be read. */
  void add(String name, Sphere sphere, Function<PointSubject, Optional<String>> read) {
    declared.put(name, new Declared(name, sphere, read));
  }

  /** A placeholder read from the task: an empty text where the subject names none. */
  void fact(String name, Sphere sphere, Function<TaskState, @Nullable String> read) {
    add(name, sphere, subject -> Optional.of(subject.task().map(read).orElse("")));
  }

  public List<String> names() {
    return List.copyOf(declared.keySet());
  }

  public List<String> taskNames() {
    return declared.values().stream()
        .filter(placeholder -> placeholder.sphere() != Sphere.BOARD)
        .map(Declared::name)
        .toList();
  }

  public Values of(PointSubject subject) {
    Map<String, Supplier<Optional<String>>> reads = new LinkedHashMap<>();
    declared.forEach(
        (name, placeholder) -> reads.put(name, () -> placeholder.read().apply(subject)));
    return new Values(reads);
  }

  private record Declared(
      String name, Sphere sphere, Function<PointSubject, Optional<String>> read) {}
}
