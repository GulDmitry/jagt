package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Judges a dry run's observed lines against the end line its case names: a miss fails, unless the
 * case ships marked expected-red, and an expected-red case that passes fails.
 */
record DryEnd(RealWorkCase work) {

  private static final Pattern STATUS = Pattern.compile("task \\S+: .*");

  Optional<String> failure(List<String> observed) {
    String expected = work.expects().dry();
    String red = work.expects().red();
    if (expected.isEmpty()) {
      return Optional.of(work.id() + " names no dry end line");
    }
    boolean hit = hit(observed);
    if (hit && !red.isEmpty()) {
      return Optional.of(
          work.id() + " is marked expected-red for " + red + " and passes: remove the mark");
    }
    if (!hit && red.isEmpty()) {
      return Optional.of(
          work.id()
              + " missed its dry end line '"
              + expected
              + "'; observed status: "
              + status(observed));
    }
    return Optional.empty();
  }

  Optional<String> reported(List<String> observed) {
    return work.expects().red().isEmpty() || hit(observed)
        ? Optional.empty()
        : Optional.of(
            "expected-red "
                + work.id()
                + " missed its dry end line '"
                + work.expects().dry()
                + "' (closed by "
                + work.expects().red()
                + "); observed status: "
                + status(observed));
  }

  private boolean hit(List<String> observed) {
    return observed.stream().anyMatch(line -> line.contains(work.expects().dry()));
  }

  private static String status(List<String> observed) {
    String lines =
        observed.stream()
            .filter(line -> STATUS.matcher(line).matches() && !line.contains(" steps: "))
            .collect(Collectors.joining("; "));
    return lines.isEmpty() ? "none" : lines;
  }
}
