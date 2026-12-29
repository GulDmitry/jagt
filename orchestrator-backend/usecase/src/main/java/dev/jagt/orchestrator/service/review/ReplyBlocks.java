package dev.jagt.orchestrator.service.review;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The blocks of {@code review_replies.md}: a heading line, then the body whose {@code Author:} line
 * jagt gave. A block with no such line reads as a person's; kind {@code unknown} is one jagt could
 * not tell.
 */
public record ReplyBlocks(List<Block> blocks) {

  public static final Pattern BLOCK = Pattern.compile("(?ms)^## ([^\\n]*)\\n(.*?)(?=^## |\\z)");

  public static final Pattern LINK =
      Pattern.compile("#(?:note_|discussion_r|issuecomment-|r)?(\\d+)\\b");

  private static final Pattern AUTHOR =
      Pattern.compile("(?m)^Author: (person|bot|reviewer|unknown)\\b[ \\t]*([^\\n]*)$");

  private static final Pattern REPLY =
      Pattern.compile("(?ms)^(?:FIXED|NO CHANGE|QUESTION)\\b[ \\t]*[-–—:]?(.*)\\z");

  public static ReplyBlocks parse(String text) {
    List<Block> blocks = new ArrayList<>();
    Matcher found = BLOCK.matcher(text);
    while (found.find()) {
      Matcher author = AUTHOR.matcher(found.group(2));
      Matcher link = LINK.matcher(found.group(1));
      String note = link.find() ? link.group(1) : "";
      Matcher reply = REPLY.matcher(found.group(2));
      boolean verdict = reply.find();
      boolean posts = !verdict || !reply.group(1).isBlank();
      String said =
          verdict
              ? reply.group(1).strip()
              : unquoted(AUTHOR.matcher(found.group(2)).replaceFirst(""));
      blocks.add(
          author.find()
              ? new Block(kind(author.group(1)), author.group(2).strip(), note, posts, said)
              : new Block(Kind.PERSON, "", note, posts, said));
    }
    return new ReplyBlocks(
        blocks.isEmpty() && !text.isBlank()
            ? List.of(new Block(Kind.PERSON, "", "", true, text.strip()))
            : blocks);
  }

  private static String unquoted(String body) {
    return body.lines()
        .filter(line -> !line.startsWith(">"))
        .collect(Collectors.joining("\n"))
        .strip();
  }

  private static Kind kind(String word) {
    return Kind.valueOf(word.toUpperCase(Locale.ROOT));
  }

  public enum Kind {
    PERSON,
    BOT,
    REVIEWER,
    UNKNOWN
  }

  /** The host's number of a note id, without its repository's or its driver's prefix. */
  public static String number(String noteId) {
    return noteId.substring(noteId.lastIndexOf(':') + 1).replaceFirst("^\\D+-", "");
  }

  /**
   * {@code note} is the number its heading links, empty where it links none; {@code posts} is false
   * only where a verdict stands with no reply after it. {@code reply} is what the box of the board
   * starts with: the text after the verdict, or the body without its quoted lines where none
   * stands.
   */
  public record Block(Kind kind, String author, String note, boolean posts, String reply) {}
}
