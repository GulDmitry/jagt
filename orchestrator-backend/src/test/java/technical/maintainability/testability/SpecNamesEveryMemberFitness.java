package technical.maintainability.testability;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaEnumConstant;
import dev.jagt.orchestrator.MainClasses;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class SpecNamesEveryMemberFitness implements Fitness {

  private static final Pattern BACKTICKED = Pattern.compile("`([^`\\n]+)`");
  private static final int NAMED_TO_OPEN = 3;

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Path specs = Objects.requireNonNull(project.root().getParent()).resolve("openspec/specs");
    return Measurement.of(unnamed(enumsByName(), specTexts(specs)));
  }

  static List<String> unnamed(Map<String, List<String>> enums, Map<String, String> specs) {
    Map<String, Spec> read = new TreeMap<>();
    specs.forEach((capability, text) -> read.put(capability, new Spec(text, tickedWords(text))));
    List<String> gaps = new ArrayList<>();
    enums.forEach((name, members) -> gap(name, members, read).ifPresent(gaps::add));
    return gaps.stream().sorted().toList();
  }

  private static Optional<String> gap(String name, List<String> members, Map<String, Spec> read) {
    Map<String, List<String>> missingBySpec = new TreeMap<>();
    read.forEach((capability, spec) -> {
      if (spec.namesToOpen(members)) {
        missingBySpec.put(capability, spec.missing(members));
      }
    });
    boolean listedWhole = missingBySpec.values().stream().anyMatch(List::isEmpty);
    if (missingBySpec.isEmpty() || listedWhole) {
      return Optional.empty();
    }
    return Optional.of(name + " is listed whole in no spec; closest " + closest(missingBySpec));
  }

  private static String closest(Map<String, List<String>> missingBySpec) {
    Map.Entry<String, List<String>> best =
        missingBySpec.entrySet().stream()
            .min(Comparator.comparingInt(entry -> entry.getValue().size()))
            .orElseThrow();
    return best.getKey() + " lacks " + String.join(", ", best.getValue());
  }

  private static Set<String> tickedWords(String text) {
    Set<String> words = new HashSet<>();
    Matcher ticked = BACKTICKED.matcher(text);
    while (ticked.find()) {
      words.add(ticked.group(1));
    }
    return words;
  }

  private static Map<String, List<String>> enumsByName() {
    Map<String, List<String>> byName = new HashMap<>();
    Set<String> twice = new HashSet<>();
    MainClasses.CODE.stream()
        .filter(JavaClass::isEnum)
        .filter(type -> !type.isAnonymousClass())
        .forEach(type -> {
          List<String> members =
              type.getEnumConstants().stream().map(JavaEnumConstant::name).toList();
          if (byName.put(type.getSimpleName(), members) != null) {
            twice.add(type.getSimpleName());
          }
        });
    twice.forEach(byName::remove);
    return byName;
  }

  private static Map<String, String> specTexts(Path specs) {
    Map<String, String> texts = new TreeMap<>();
    try (Stream<Path> capabilities = Files.list(specs)) {
      for (Path capability : capabilities.toList()) {
        Path spec = capability.resolve("spec.md");
        if (Files.isRegularFile(spec)) {
          texts.put(capability.getFileName().toString(), Files.readString(spec));
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read the specs under " + specs, e);
    }
    return texts;
  }

  private record Spec(String text, Set<String> ticked) {

    boolean namesToOpen(List<String> members) {
      return members.stream().filter(ticked::contains).count() >= NAMED_TO_OPEN;
    }

    List<String> missing(List<String> members) {
      return members.stream().filter(member -> !names(member)).toList();
    }

    private boolean names(String member) {
      String words = Pattern.quote(member.toLowerCase(Locale.ROOT)).replace("_", "\\E[ _-]\\Q");
      return Pattern.compile(
              "(?<![A-Za-z0-9])" + words + "(?![A-Za-z0-9])", Pattern.CASE_INSENSITIVE)
          .matcher(text)
          .find();
    }
  }
}
