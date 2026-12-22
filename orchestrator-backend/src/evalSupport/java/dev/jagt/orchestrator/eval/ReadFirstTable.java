package dev.jagt.orchestrator.eval;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The rows of the table `AGENTS.md` names "Read before you plan or change". */
public final class ReadFirstTable {

  private static final String HEADING = "## Read before you plan or change";
  private static final String HEADER_CELL = "about to touch";
  private static final Pattern LINK = Pattern.compile("\\]\\(([^)#]+)[^)]*\\)");
  private static final Pattern ROW = Pattern.compile("^\\| (.+?) \\| (.+) \\|$");

  private ReadFirstTable() {}

  public static List<Row> in(Path agents) {
    try {
      List<String> lines = Files.readAllLines(agents);
      int start = lines.indexOf(HEADING);
      return lines.stream()
          .skip(start + 1L)
          .takeWhile(line -> !line.startsWith("## "))
          .map(ROW::matcher)
          .filter(Matcher::matches)
          .filter(row -> !HEADER_CELL.equals(row.group(1)))
          .map(row -> new Row(row.group(1), links(row.group(2))))
          .toList();
    } catch (IOException unreadable) {
      throw new UncheckedIOException("cannot read " + agents, unreadable);
    }
  }

  private static Set<String> links(String cell) {
    Set<String> files = new LinkedHashSet<>();
    Matcher link = LINK.matcher(cell);
    while (link.find()) {
      files.add(link.group(1));
    }
    return files;
  }

  public record Row(String about, Set<String> files) {}
}
