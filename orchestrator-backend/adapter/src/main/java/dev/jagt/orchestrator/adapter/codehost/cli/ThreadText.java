package dev.jagt.orchestrator.adapter.codehost.cli;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A thread worded as {@code ReviewFacts} reads it: its link on the first line, then one line per
 * note, oldest first.
 */
public final class ThreadText {

  private static final int MAX_WORDS = 60;
  private static final int MAX_CHARS = 2000;
  private static final Pattern WORD = Pattern.compile("\\s+");

  private ThreadText() {}

  /**
   * Each body is cut at its first {@code MAX_WORDS} words, so a thread read twice reads alike. A
   * thread is answered at its newest note, so an over-long one loses its head.
   */
  public static String of(String link, List<Note> notes) {
    StringBuilder thread = new StringBuilder(link);
    for (Note note : notes) {
      thread.append('\n').append(note.author()).append(": ").append(words(note.body()));
    }
    return thread.length() <= MAX_CHARS
        ? thread.toString()
        : "…" + thread.substring(thread.length() - MAX_CHARS);
  }

  private static String words(String body) {
    return WORD.splitAsStream(body.strip()).limit(MAX_WORDS).collect(Collectors.joining(" "));
  }

  public record Note(String author, String body) {}
}
