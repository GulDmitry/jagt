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
    Section section = new Section();
    for (String line : ticket.lines().toList()) {
      if (HEADING.matcher(line).matches()) {
        section.open();
      } else if (ANY_HEADING.matcher(line).matches()) {
        section.close();
      } else {
        section.offer(ITEM.matcher(line));
      }
    }
    return section.items;
  }

  private static final class Section {

    private int items;
    private int indent = -1;
    private boolean open;

    void open() {
      open = true;
      indent = -1;
    }

    void close() {
      open = false;
    }

    void offer(Matcher item) {
      if (open && item.matches()) {
        int depth = item.group(1).length();
        indent = indent < 0 ? depth : indent;
        items += depth == indent ? 1 : 0;
      }
    }
  }
}
