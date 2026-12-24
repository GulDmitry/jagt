package dev.jagt.orchestrator.notify.template;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class MessageTemplate {

  public static final List<String> PLACEHOLDERS =
      List.of(
          "task",
          "alias",
          "ticket",
          "title",
          "body",
          "status",
          "said",
          "next",
          "project",
          "requests",
          "request",
          "pipeline",
          "sha",
          "board",
          "role",
          "stop",
          "who",
          "origin");

  public static final List<String> OF_ANY_POINT = List.of("title", "body", "board");

  private static final Pattern TOKEN = Pattern.compile("\\{([a-z]+)}");

  private MessageTemplate() {}

  public static List<String> unknownIn(String template) {
    return namedIn(template).filter(name -> !PLACEHOLDERS.contains(name)).distinct().toList();
  }

  public static List<String> ofTaskIn(String template) {
    return namedIn(template)
        .filter(PLACEHOLDERS::contains)
        .filter(name -> !OF_ANY_POINT.contains(name))
        .distinct()
        .toList();
  }

  public static String fill(String template, Map<String, Supplier<String>> values) {
    return TOKEN
        .matcher(template)
        .replaceAll(found ->
            Matcher.quoteReplacement(
                values.containsKey(found.group(1))
                    ? values.get(found.group(1)).get()
                    : found.group()));
  }

  private static Stream<String> namedIn(String template) {
    return TOKEN.matcher(template).results().map(found -> found.group(1));
  }
}
