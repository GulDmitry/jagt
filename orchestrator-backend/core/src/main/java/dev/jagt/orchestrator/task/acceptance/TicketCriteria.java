package dev.jagt.orchestrator.task.acceptance;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** How many criteria a ticket's text lists under its criteria heading; zero where none. */
public final class TicketCriteria {

  private static final Pattern HEADING =
      Pattern.compile("^\\s*(#+\\s*)?(?:\\w+\\s+)?criteria\\W*$", Pattern.CASE_INSENSITIVE);
  private static final Pattern ANY_HEADING = Pattern.compile("^\\s*#+\\s+\\S.*");
  private static final Pattern ITEM = Pattern.compile("^(\\s*)(?:[-*]|\\d+[.)])\\s+\\S.*");

  private TicketCriteria() {}

  public static int count(String ticket) {
    int items = 0;
    int indent = -1;
    boolean inSection = false;
    for (String line : ticket.lines().toList()) {
      Matcher item = ITEM.matcher(line);
      if (HEADING.matcher(line).matches()) {
        inSection = true;
        indent = -1;
      } else if (ANY_HEADING.matcher(line).matches()) {
        inSection = false;
      } else if (inSection && item.matches()) {
        int depth = item.group(1).length();
        indent = indent < 0 ? depth : indent;
        if (depth == indent) {
          items++;
        }
      }
    }
    return items;
  }
}
