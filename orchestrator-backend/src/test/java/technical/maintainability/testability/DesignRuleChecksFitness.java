package technical.maintainability.testability;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DesignRuleChecksFitness implements Fitness {

  private static final List<Path> DOCS =
      List.of(
          Path.of("../docs/rules/design.md"),
          Path.of("../docs/rules/design-elements.md"),
          Path.of("../docs/rules/design/ux.md"));
  private static final Pattern MARKER = Pattern.compile("(?s)<!--\\s*check:\\s*(.+?)\\s*-->");
  private static final Pattern REASON = Pattern.compile("none:\\s*\\S+(?:\\s+\\S+){2,}");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    String corpus = CheckCorpus.text();
    List<String> findings = new ArrayList<>();
    for (Path doc : DOCS) {
      findings.addAll(
          findings(
              doc.getFileName().toString(),
              CheckCorpus.readAll(doc),
              id -> CheckCorpus.exists(corpus, id)));
    }
    return Measurement.of(findings);
  }

  static List<String> findings(String doc, String text, Predicate<String> exists) {
    List<String> findings = new ArrayList<>();
    for (List<String> block : DesignBlocks.blocks(text.lines().toList())) {
      String label = doc + ": " + block.get(0).strip();
      Matcher marker = MARKER.matcher(String.join("\n", block));
      if (marker.find()) {
        findings.addAll(markerFindings(marker.group(1), label, exists));
      } else {
        findings.add("no check marker, " + label);
      }
    }
    return findings;
  }

  private static List<String> markerFindings(String value, String label, Predicate<String> exists) {
    if (value.startsWith("none")) {
      return REASON.matcher(value).matches()
          ? List.of()
          : List.of("none without a reason, " + label);
    }
    return Arrays.stream(value.split(","))
        .map(String::strip)
        .filter(id -> !exists.test(id))
        .map(id -> "check '" + id + "' not found, " + label)
        .toList();
  }
}
