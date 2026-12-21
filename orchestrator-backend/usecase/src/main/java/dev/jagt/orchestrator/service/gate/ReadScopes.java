package dev.jagt.orchestrator.service.gate;

import dev.jagt.orchestrator.port.assistant.CheckerReader;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.With;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** What each running headless call may touch, keyed by the fence its hook names. */
@Component
public class ReadScopes {

  static final int MAX_CALLS = 50;
  static final int MAX_LINE = 200;

  private final Map<String, ReadScope> open = new ConcurrentHashMap<>();
  private final Map<String, Integer> refusalsByAsked = new ConcurrentHashMap<>();
  private final Map<String, List<String>> heard = new ConcurrentHashMap<>();
  private final Map<String, Integer> answerNowAfter = new ConcurrentHashMap<>();

  public void open(String fence, ReadScope scope) {
    open.put(fence, scope);
  }

  public void answerNowAfter(String fence, int calls) {
    answerNowAfter.put(fence, calls);
  }

  /** True once per fence: on the call that reaches the count its run was to answer by. */
  public boolean answerNow(String fence) {
    Integer limit = answerNowAfter.get(fence);
    return limit != null
        && heard.getOrDefault(fence, List.of()).size() >= limit
        && answerNowAfter.remove(fence, limit);
  }

  /** False where no call ever asked under the fence: its hook never ran. */
  public boolean close(String fence) {
    open.remove(fence);
    heard.remove(fence);
    answerNowAfter.remove(fence);
    return refusalsByAsked.remove(fence) != null;
  }

  /**
   * One line per call the run made, so where an answer came from is read off the run, not off the
   * answer.
   */
  public void hear(String fence, String tool, Object input) {
    if (!open.containsKey(fence)) {
      return;
    }
    String line = tool + " " + input;
    List<String> calls = heard.computeIfAbsent(fence, _ -> new CopyOnWriteArrayList<>());
    if (calls.size() < MAX_CALLS) {
      calls.add(line.length() <= MAX_LINE ? line : line.substring(0, MAX_LINE) + "…");
    }
  }

  /** The run under {@code fence} was refused a tool: asking it again meets the same refusal. */
  public void refuse(String fence) {
    if (open.containsKey(fence)) {
      refusalsByAsked.merge(fence, 1, Integer::sum);
    }
  }

  public int refusals(String fence) {
    return refusalsByAsked.getOrDefault(fence, 0);
  }

  public List<String> heard(String fence) {
    return List.copyOf(heard.getOrDefault(fence, List.of()));
  }

  /** The scope held under {@code fence}, counting the call as one the fence heard. */
  public Optional<ReadScope> ask(@Nullable String fence) {
    if (fence == null) {
      return Optional.empty();
    }
    Optional<ReadScope> scope = Optional.ofNullable(open.get(fence));
    scope.ifPresent(_ -> refusalsByAsked.putIfAbsent(fence, 0));
    return scope;
  }

  /**
   * {@code tools} are tool names or globs; {@code roots} bound the file tools; {@code git} admits
   * the read-only git subcommands inside them; {@code writes} are globs a tool only a glob allowed
   * must not match; {@code fetchable} are the URLs a web fetch may reach, each itself and what lies
   * below it; a {@code workspace} may also be written and run its commands. A tool in {@code
   * navigating} goes only to a fetchable {@code url}; one in {@code looking} runs but never with a
   * file argument.
   */
  @With
  public record ReadScope(
      List<Path> roots,
      List<String> tools,
      boolean git,
      List<String> writes,
      List<String> fetchable,
      List<String> navigating,
      List<String> looking,
      Optional<CheckerReader.Workspace> workspace) {

    public ReadScope(
        List<Path> roots,
        List<String> tools,
        boolean git,
        List<String> writes,
        List<String> fetchable,
        List<String> navigating,
        List<String> looking) {
      this(roots, tools, git, writes, fetchable, navigating, looking, Optional.empty());
    }

    public ReadScope(List<Path> roots, List<String> tools, boolean git) {
      this(roots, tools, git, List.of(), List.of());
    }

    public ReadScope(
        List<Path> roots,
        List<String> tools,
        boolean git,
        List<String> writes,
        List<String> fetchable) {
      this(roots, tools, git, writes, fetchable, List.of(), List.of(), Optional.empty());
    }
  }
}
