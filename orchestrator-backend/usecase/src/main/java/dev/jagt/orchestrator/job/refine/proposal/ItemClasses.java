package dev.jagt.orchestrator.job.refine.proposal;

import dev.jagt.orchestrator.job.refine.source.RefineItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Names the class of an item: its source and the first words of its subject, and its kind, {@code
 * security} or {@code data} where the subject says so.
 */
@Component
public class ItemClasses {

  static final String SECURITY = "security";
  static final String DATA = "data";
  static final String OTHER = "other";

  private static final int SUBJECT_WORDS = 3;

  public ClassedItem of(RefineItem item) {
    List<String> words = words(item.subject());
    String key =
        Stream.concat(Stream.of(item.source()), words.stream().limit(SUBJECT_WORDS))
            .collect(Collectors.joining("-"));
    return new ClassedItem(
        key, kind(words), item.at(), item.task(), item.source(), item.subject(), item.ref());
  }

  private static List<String> words(String text) {
    List<String> words = new ArrayList<>();
    StringBuilder word = new StringBuilder();
    for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
      if (Character.isLetterOrDigit(c)) {
        word.append(c);
      } else if (!word.isEmpty()) {
        words.add(word.toString());
        word.setLength(0);
      }
    }
    if (!word.isEmpty()) {
      words.add(word.toString());
    }
    return words;
  }

  private static String kind(List<String> words) {
    return words.stream()
        .filter(word -> SECURITY.equals(word) || DATA.equals(word))
        .findFirst()
        .orElse(OTHER);
  }
}
