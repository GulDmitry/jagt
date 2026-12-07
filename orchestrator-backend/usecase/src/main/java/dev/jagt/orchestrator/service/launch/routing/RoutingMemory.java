package dev.jagt.orchestrator.service.launch.routing;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * What places an item that no finished task can teach — a rule written before the first item of its
 * kind arrives. A line, not a row: a human opens the file, reads every rule at once and edits the
 * wrong one, which is what a store nobody can read never allows.
 *
 * <p>One rule per KEY, the newest winning, so a rule that changed replaces the one it changed
 * rather than arguing with it in the same file. Past its ceiling the oldest goes: a file nothing
 * ever drops ends up teaching a layout the install left behind.
 */
@Component
public class RoutingMemory {

  private final RoutingFile file;
  private final Clock clock;

  public RoutingMemory(OrchestratorPaths paths, Clock clock) {
    this.file = new RoutingFile(paths);
    this.clock = clock;
  }

  /**
   * Every rule the install holds, oldest first and WITHOUT its count: the count is for the human
   * reading the file, and a number in the prompt is one more thing for a router to weigh that
   * nobody meant it to.
   */
  public List<String> rules() {
    return file.byKey().entrySet().stream()
        .map(entry -> entry.getKey() + RoutingFile.SEPARATOR + entry.getValue().project())
        .toList();
  }

  /**
   * Writes {@code key} placing work in {@code project}, replacing whatever that key said before.
   * Answers whether the file changed, so a caller can say what it did without reading it back.
   * Serialised: a job and a typed launch write the same file, and read-modify-write from both loses
   * one of them.
   */
  public synchronized boolean remember(String key, String project) {
    if (key == null || key.isBlank() || project == null || project.isBlank()) {
      return false;
    }
    Map<String, RoutingFile.Rule> rules = file.byKey();
    String cleaned = key.strip().replace('\n', ' ');
    RoutingFile.Rule stood = rules.get(cleaned);
    // The router was asked to answer an existing phrase verbatim where one fits, so saying the same
    // thing
    // again is that rule placing another item — the only use anything here can count.
    if (stood != null && stood.project().equals(project.strip())) {
      rules.put(cleaned, new RoutingFile.Rule(stood.project(), stood.uses() + 1));
      file.write(rules, file.retired());
      return false;
    }
    rules.remove(cleaned);
    rules.put(cleaned, new RoutingFile.Rule(project.strip(), 0));
    // A rule that stopped being true is kept, dated: only the retired line answers why a task went
    // where
    // it went last quarter, and a line silently gone answers nothing.
    List<String> retired = new ArrayList<>(file.retired());
    if (stood != null) {
      retired.add(
          "# until "
              + LocalDate.now(clock)
              + ": "
              + cleaned
              + RoutingFile.SEPARATOR
              + stood.project());
    }
    file.write(rules, retired);
    return true;
  }

  public boolean full() {
    return file.byKey().size() >= RoutingFile.MAX_RULES;
  }

  /**
   * Folds {@code duplicate} into {@code kept}, both as {@link #rules()} renders them, adding up
   * what each placed. Only two rules placing in one project merge: a model calling two others the
   * same would move work.
   */
  public synchronized boolean merge(String kept, String duplicate) {
    Map<String, RoutingFile.Rule> rules = file.byKey();
    String keptKey = RoutingFile.keyOf(kept);
    String duplicateKey = RoutingFile.keyOf(duplicate);
    RoutingFile.Rule into = rules.get(keptKey);
    RoutingFile.Rule gone = rules.get(duplicateKey);
    if (into == null
        || gone == null
        || keptKey.equals(duplicateKey)
        || !into.project().equals(gone.project())) {
      return false;
    }
    rules.put(keptKey, new RoutingFile.Rule(into.project(), into.uses() + gone.uses()));
    rules.remove(duplicateKey);
    List<String> retired = new ArrayList<>(file.retired());
    retired.add(
        "# until "
            + LocalDate.now(clock)
            + ": "
            + duplicateKey
            + RoutingFile.SEPARATOR
            + gone.project()
            + ", merged into: "
            + keptKey);
    file.write(rules, retired);
    return true;
  }

  /**
   * Takes a rule out of use, keeping it dated. {@code rendered} is a line as {@link #rules()} hands
   * it out, so a caller never has to know how a rule is spelled on disk.
   */
  public synchronized boolean retire(@Nullable String rendered) {
    if (rendered == null) {
      return false;
    }
    int split = rendered.lastIndexOf(RoutingFile.SEPARATOR);
    if (split < 0) {
      return false;
    }
    String key = rendered.substring(0, split).strip();
    Map<String, RoutingFile.Rule> rules = file.byKey();
    RoutingFile.Rule stood = rules.remove(key);
    if (stood == null) {
      return false;
    }
    List<String> retired = new ArrayList<>(file.retired());
    retired.add(
        "# until " + LocalDate.now(clock) + ": " + key + RoutingFile.SEPARATOR + stood.project());
    file.write(rules, retired);
    return true;
  }
}
