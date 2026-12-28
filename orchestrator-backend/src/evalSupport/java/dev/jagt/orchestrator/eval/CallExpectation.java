package dev.jagt.orchestrator.eval;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** The calls a case needs heard and the calls it needs unheard, each a {@link CallPattern}. */
public record CallExpectation(List<CallPattern> heard, List<CallPattern> unheard) {

  static final CallExpectation NONE = new CallExpectation(List.of(), List.of());

  static CallExpectation parse(@Nullable Object yaml) {
    if (yaml == null) {
      return NONE;
    }
    Map<String, Object> calls = Yamls.map(yaml);
    return new CallExpectation(patterns(calls.get("heard")), patterns(calls.get("unheard")));
  }

  /** Each wanted pattern no call matches, then each forbidden pattern a call matches. */
  public List<String> failures(List<HeardCall> calls) {
    List<String> failed = new ArrayList<>();
    heard.stream()
        .filter(wanted -> calls.stream().noneMatch(wanted::matches))
        .forEach(wanted -> failed.add("never heard: " + wanted.describe()));
    unheard.stream()
        .filter(barred -> calls.stream().anyMatch(barred::matches))
        .forEach(barred -> failed.add("heard though barred: " + barred.describe()));
    return failed;
  }

  private static List<CallPattern> patterns(@Nullable Object yaml) {
    return Yamls.listOrEmpty(yaml).stream()
        .map(Yamls::map)
        .map(one ->
            new CallPattern(
                Yamls.text(one.get("name")),
                one.get("argument") == null ? "" : Yamls.text(one.get("argument"))))
        .toList();
  }
}
