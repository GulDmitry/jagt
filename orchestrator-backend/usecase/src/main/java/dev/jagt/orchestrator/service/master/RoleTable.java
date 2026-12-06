package dev.jagt.orchestrator.service.master;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** The roles a brief names in its table: a row each, columns past the question found by header. */
final class RoleTable {

  private static final int ROW_CELLS = 2;
  private static final String ROLE_COLUMN = "role";

  /** Commas and blanks part globs, but not inside a brace's alternatives. */
  private static final Pattern GLOBS = Pattern.compile("[,\\s]+(?![^{]*})");

  private RoleTable() {}

  /**
   * The Master's own table where its brief has one, else the author's: the Master extends the
   * session.
   */
  static List<PanelRole> roles(String brief, String authorBrief) {
    List<PanelRole> own = table(brief);
    List<PanelRole> roles = own.isEmpty() ? table(authorBrief) : own;
    return roles.isEmpty()
        ? List.of(new PanelRole("reviewer", "every question your brief asks", "", List.of(), ""))
        : roles;
  }

  /** Columns past the question are found by their header's name. */
  private static List<PanelRole> table(String brief) {
    List<PanelRole> roles = new ArrayList<>();
    List<String> header = List.of();
    for (String line : brief.lines().map(String::strip).toList()) {
      List<String> cells =
          line.startsWith("|")
              ? Arrays.stream(line.substring(1).split("\\|")).map(String::strip).toList()
              : List.of();
      if (cells.size() < ROW_CELLS) {
        header = List.of();
      } else if (ROLE_COLUMN.equalsIgnoreCase(cells.getFirst())) {
        header = cells.stream().map(cell -> cell.toLowerCase(Locale.ROOT)).toList();
      } else if (!header.isEmpty() && !cells.getFirst().startsWith("-")) {
        roles.add(
            new PanelRole(
                cells.get(0),
                cells.get(1),
                cell(cells, header, "model"),
                GLOBS
                    .splitAsStream(cell(cells, header, "applies").replace("`", ""))
                    .filter(glob -> !glob.isEmpty())
                    .toList(),
                cell(cells, header, "unless")));
      }
    }
    return roles;
  }

  private static String cell(List<String> cells, List<String> header, String column) {
    int at = header.indexOf(column);
    return at > 1 && at < cells.size() ? cells.get(at) : "";
  }
}
