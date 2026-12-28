package dev.jagt.orchestrator.service.report;

import java.util.ArrayList;
import java.util.List;

/** The fenced {@code mermaid} blocks of a markdown text, in order. */
final class MermaidFences {

  private static final String OPEN = "```mermaid";
  private static final String CLOSE = "```";

  private MermaidFences() {}

  static List<Fence> of(String markdown) {
    List<Fence> fences = new ArrayList<>();
    List<String> lines = markdown.lines().map(String::strip).toList();
    int at = lines.indexOf(OPEN);
    while (at >= 0) {
      int end = lines.subList(at + 1, lines.size()).indexOf(CLOSE);
      int close = end < 0 ? lines.size() : at + 1 + end;
      fences.add(new Fence(fences.size() + 1, at + 1, body(markdown, at + 1, close)));
      int next = lines.subList(Math.min(close + 1, lines.size()), lines.size()).indexOf(OPEN);
      at = next < 0 ? -1 : close + 1 + next;
    }
    return List.copyOf(fences);
  }

  private static String body(String markdown, int from, int to) {
    List<String> lines = markdown.lines().toList();
    return String.join("\n", lines.subList(from, to)) + "\n";
  }

  record Fence(int ordinal, int line, String text) {}
}
