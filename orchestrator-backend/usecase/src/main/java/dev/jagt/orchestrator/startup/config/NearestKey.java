package dev.jagt.orchestrator.startup.config;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * The known name a misspelt key is closest to by edit distance, a swap of two neighbouring letters
 * counting once; none when no name is within a third of its length.
 */
final class NearestKey {

  private static final int TYPO_SHARE = 3;

  private NearestKey() {}

  static Optional<String> among(String written, Set<String> known) {
    String lowered = written.toLowerCase(Locale.ROOT);
    int reach = Math.max(1, written.length() / TYPO_SHARE);
    String nearest = null;
    int best = reach + 1;
    for (String name : known) {
      int distance = distance(lowered, name.toLowerCase(Locale.ROOT));
      if (distance < best) {
        best = distance;
        nearest = name;
      }
    }
    return Optional.ofNullable(nearest);
  }

  private static int distance(String from, String to) {
    int[][] table = new int[from.length() + 1][to.length() + 1];
    for (int line = 0; line <= from.length(); line++) {
      table[line][0] = line;
    }
    for (int column = 0; column <= to.length(); column++) {
      table[0][column] = column;
    }
    for (int line = 1; line <= from.length(); line++) {
      for (int column = 1; column <= to.length(); column++) {
        table[line][column] = cell(table, from, to, line, column);
      }
    }
    return table[from.length()][to.length()];
  }

  private static int cell(int[][] table, String from, String to, int line, int column) {
    int substitution = from.charAt(line - 1) == to.charAt(column - 1) ? 0 : 1;
    int best =
        Math.min(
            table[line - 1][column - 1] + substitution,
            Math.min(table[line - 1][column], table[line][column - 1]) + 1);
    return swapped(from, to, line, column) ? Math.min(best, table[line - 2][column - 2] + 1) : best;
  }

  private static boolean swapped(String from, String to, int line, int column) {
    return line > 1
        && column > 1
        && from.charAt(line - 1) == to.charAt(column - 2)
        && from.charAt(line - 2) == to.charAt(column - 1);
  }
}
