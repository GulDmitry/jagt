package dev.jagt.orchestrator.port.codehost;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.regex.Pattern;

/**
 * The commits a task's request branches last had pushed, one {@code project=commit} entry per
 * repository joined by commas, the commit lower-case hex. Blank where a read could not name them.
 * Serialised as that text.
 */
public record PushedTips(@JsonValue String value) {

  public static final PushedTips UNREAD = new PushedTips("");

  private static final Pattern ENTRIES =
      Pattern.compile("(?:[^=,\\s]+=)?[0-9a-f]+(?:,(?:[^=,\\s]+=)?[0-9a-f]+)*");

  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
  public PushedTips {
    value = value == null ? "" : value;
    if (!value.isEmpty() && !ENTRIES.matcher(value).matches()) {
      throw new IllegalArgumentException("pushed tips are project=hex entries");
    }
  }

  public boolean unread() {
    return value.isEmpty();
  }
}
