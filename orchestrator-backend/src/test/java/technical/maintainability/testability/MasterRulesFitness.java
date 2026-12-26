package technical.maintainability.testability;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Premise;
import dev.jagt.orchestrator.service.master.MasterStopAnswer;
import dev.jagt.orchestrator.service.master.PanelRole;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class MasterRulesFitness implements Fitness {

  private static final Pattern OUTCOME =
      Pattern.compile("\\b(must|never|always|only)\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern BACKTICKED = Pattern.compile("`([^`]+)`");
  private static final Pattern ANSWER_TEMPLATE = Pattern.compile("([a-z]+): <[^>]+>");
  private static final String TABLE_ROW = "| ";
  private static final String TABLE_KEY = "role";
  private static final String MOVE = "move: ";
  private static final String CASES = "cases.md.dist";
  private static final List<String> TEXTS = List.of("brief.md.dist", CASES);

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Path master = Objects.requireNonNull(project.root().getParent()).resolve("roles/master");
    Set<String> named = fieldsOfTheReply();
    named.addAll(pressIds(lines(master.resolve(CASES))));
    List<String> unruled = new ArrayList<>();
    for (String text : TEXTS) {
      unruled.addAll(unruled(text, lines(master.resolve(text)), named));
    }
    return Measurement.of(unruled);
  }

  static List<String> unruled(String text, List<String> lines, Set<String> named) {
    return lines.stream()
        .filter(line -> isRule(line) && !namesOne(line, named))
        .map(line -> text + ": " + line.strip())
        .toList();
  }

  static boolean isRule(String line) {
    return OUTCOME.matcher(line).find();
  }

  static Set<String> pressIds(List<String> cases) {
    Set<String> ids = new HashSet<>();
    cases.stream()
        .filter(line -> line.startsWith(MOVE))
        .forEach(line -> ids.add(line.substring(MOVE.length()).strip()));
    return ids;
  }

  private static boolean namesOne(String line, Set<String> named) {
    Matcher token = BACKTICKED.matcher(line);
    while (token.find()) {
      if (named.contains(nameOf(token.group(1)))) {
        return true;
      }
    }
    return false;
  }

  private static String nameOf(String token) {
    Matcher answer = ANSWER_TEMPLATE.matcher(token);
    if (answer.matches()) {
      return answer.group(1);
    }
    return token.startsWith(TABLE_ROW) ? TABLE_KEY : token;
  }

  private static Set<String> fieldsOfTheReply() {
    Set<String> names = new HashSet<>();
    Stream.of(Judgement.class, Finding.class, Premise.class, PanelRole.class)
        .flatMap(reply -> Stream.of(reply.getRecordComponents()))
        .map(RecordComponent::getName)
        .forEach(names::add);
    Stream.of(MasterStopAnswer.Kind.values())
        .map(kind -> kind.name().toLowerCase(Locale.ROOT))
        .forEach(names::add);
    names.add(TABLE_KEY);
    return names;
  }

  static List<String> lines(Path file) {
    try {
      return Files.readAllLines(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }
}
