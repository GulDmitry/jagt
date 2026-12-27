package dev.jagt.orchestrator.notify.template.sphere;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * The placeholders of one subject, each read at most once. A value is empty where its source could
 * not be read, and an empty text where it holds nothing.
 */
public final class Values {

  private final Map<String, Supplier<Optional<String>>> reads;
  private final Map<String, Optional<String>> read = new TreeMap<>();

  public Values(Map<String, Supplier<Optional<String>>> reads) {
    this.reads = Map.copyOf(reads);
  }

  public synchronized Optional<String> of(String name) {
    Supplier<Optional<String>> reader = reads.get(name);
    if (reader == null) {
      return Optional.empty();
    }
    return read.computeIfAbsent(name, _ -> reader.get());
  }

  public String textOf(String name) {
    return of(name).orElse("");
  }

  /** Every placeholder's text, an unread one as an empty text. */
  public Map<String, String> all() {
    Map<String, String> texts = new TreeMap<>();
    reads.keySet().forEach(name -> texts.put(name, textOf(name)));
    return texts;
  }

  /** The reads a template fills from, so a name the template never uses is never read. */
  public Map<String, Supplier<String>> forTemplate() {
    Map<String, Supplier<String>> lazy = new TreeMap<>();
    reads.keySet().forEach(name -> lazy.put(name, () -> textOf(name)));
    return lazy;
  }
}
