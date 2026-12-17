package technical.maintainability.analysability;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BoardLinterInventoryFitness implements Fitness {

  private static final Map<String, Path> CONFIGS =
      Map.of(
          "eslint", Path.of("../board/eslint.config.js"),
          "stylelint", Path.of("../board/stylelint.config.js"),
          "html-validate", Path.of("../board/.htmlvalidate.mjs"));
  private static final String ON = "on";
  private static final String NEEDS_CONFIG = "needs-config";
  private static final Set<String> VERDICTS = Set.of(ON, "owned", "contradicts", NEEDS_CONFIG);
  private static final Pattern OFF_KEY =
      Pattern.compile("[\"']([a-z][a-z0-9/-]*)[\"']\\s*:\\s*(?:null|\"off\")");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    List<String> findings = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    List<String> rows = lines(Path.of("gradle/board-linters.tsv"));
    for (String row : rows.subList(1, rows.size())) {
      String[] cells = row.split("\t", -1);
      Path config = cells.length == 4 ? CONFIGS.get(cells[0]) : null;
      if (config == null || !VERDICTS.contains(cells[2]) || cells[3].isBlank()) {
        findings.add("malformed row: " + row);
      } else {
        findings.addAll(rowFindings(cells, read(config), seen));
      }
    }
    CONFIGS.forEach((tool, config) -> {
      Matcher off = OFF_KEY.matcher(read(config));
      while (off.find()) {
        if (!seen.contains(tool + " " + off.group(1))) {
          findings.add("off without a row: " + tool + " " + off.group(1));
        }
      }
    });
    return Measurement.of(findings);
  }

  private static List<String> rowFindings(String[] cells, String config, Set<String> seen) {
    List<String> findings = new ArrayList<>();
    String key = cells[0] + " " + cells[1];
    if (!seen.add(key)) {
      findings.add("duplicate row: " + key);
    }
    Matcher set =
        Pattern.compile("[\"']?" + Pattern.quote(cells[1]) + "[\"']?\\s*:\\s*(null|\"off\")?")
            .matcher(config);
    boolean present = set.find();
    boolean off = present && set.group(1) != null;
    String verdict = cells[2];
    boolean consistent = consistent(verdict, present, off);
    if (!consistent) {
      findings.add("verdict " + verdict + " contradicts the config: " + key);
    }
    return findings;
  }

  private static boolean consistent(String verdict, boolean present, boolean off) {
    if (ON.equals(verdict)) {
      return present && !off;
    }
    if (NEEDS_CONFIG.equals(verdict)) {
      return !present;
    }
    return off;
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  private static List<String> lines(Path file) {
    try {
      return Files.readAllLines(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }
}
