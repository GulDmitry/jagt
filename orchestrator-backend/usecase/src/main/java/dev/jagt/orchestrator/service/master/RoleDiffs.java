package dev.jagt.orchestrator.service.master;

import java.util.List;
import java.util.Optional;

/**
 * A role's share of a quoted diff: the file diffs under its {@code applies} paths. Lines that are
 * no file diff (repository headings, new files, totals) stay for every role.
 */
final class RoleDiffs {

  static final String SCOPED =
      "Only the diff under your paths is quoted above; read the rest with git where you need it.\n";

  private static final String FILE_START = "diff --git ";

  private static final List<String> NOT_A_FILE =
      List.of("# ", "New files, not in the diff: ", "omitted: ", "The whole diff since the base");

  private RoleDiffs() {}

  /** The same instance where the role reads the whole diff. */
  static QuotedRound scoped(QuotedRound read, PanelRole role) {
    if (role.applies().isEmpty() || read.diff().isBlank()) {
      return read;
    }
    String own = own(read.diff(), role);
    return own.equals(read.diff()) ? read : read.withDiff(own);
  }

  /** Blank where the diff holds file diffs and none is the role's. */
  private static String own(String diff, PanelRole role) {
    StringBuilder own = new StringBuilder(diff.length());
    boolean keep = true;
    int files = 0;
    int kept = 0;
    for (String line : diff.lines().toList()) {
      if (line.startsWith(FILE_START)) {
        files++;
        keep = role.reads(Optional.of(List.of(pathOf(line))));
        kept += keep ? 1 : 0;
      } else if (NOT_A_FILE.stream().anyMatch(line::startsWith)) {
        keep = true;
      }
      if (keep) {
        own.append(line).append('\n');
      }
    }
    return files > 0 && kept == 0 ? "" : own.toString();
  }

  private static String pathOf(String header) {
    String line = header.strip();
    return line.substring(line.lastIndexOf(" b/") + 3);
  }
}
