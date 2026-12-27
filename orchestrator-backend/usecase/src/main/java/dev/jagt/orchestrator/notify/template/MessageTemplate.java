package dev.jagt.orchestrator.notify.template;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class MessageTemplate {

  private static final Pattern TOKEN = Pattern.compile("\\{([a-zA-Z]+)}");

  private MessageTemplate() {}

  public static List<String> unknownIn(String template, Collection<String> known) {
    return namedIn(template).filter(name -> !known.contains(name)).distinct().toList();
  }

  public static List<String> ofTaskIn(String template, Collection<String> ofTask) {
    return namedIn(template).filter(ofTask::contains).distinct().toList();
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
