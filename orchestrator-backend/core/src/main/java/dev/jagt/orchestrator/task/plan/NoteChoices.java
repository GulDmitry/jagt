package dev.jagt.orchestrator.task.plan;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record NoteChoices(List<String> options, @Nullable String pick) {

  public static final NoteChoices NONE = new NoteChoices(List.of(), null);

  private static final String OPTION = "option:";

  private static final String PICK = "pick:";

  // The text after the dash is the option's cost, which the question already carries.
  private static final String COST = " — ";

  public static NoteChoices parse(String notes) {
    List<String> options = new ArrayList<>();
    String pick = null;
    for (String raw : notes.lines().toList()) {
      String line = raw.strip();
      if (line.startsWith("- ")) {
        line = line.substring(2).strip();
      }
      if (line.startsWith(OPTION)) {
        options.add(answerIn(line.substring(OPTION.length())));
      } else if (line.startsWith(PICK)) {
        pick = answerIn(line.substring(PICK.length()));
      }
    }
    List<String> named = options.stream().filter(answer -> !answer.isEmpty()).distinct().toList();
    return named.isEmpty() ? NONE : new NoteChoices(named, named.contains(pick) ? pick : null);
  }

  private static String answerIn(String text) {
    int cost = text.indexOf(COST);
    return (cost < 0 ? text : text.substring(0, cost)).strip();
  }
}
