package technical.maintainability.testability;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

public final class BriefRuleCasesFitness implements Fitness {

  private static final String DECLARED = "src/test/resources/brief-rule-checks.yml";

  private static final List<String> TEXTS = List.of("brief.md.dist", "cases.md.dist");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Path roles = Objects.requireNonNull(project.root().getParent()).resolve("roles");
    DeclaredBriefChecks declared = DeclaredBriefChecks.read(project.root().resolve(DECLARED));
    List<String> findings = new ArrayList<>(declared.unbacked(project.root()));
    for (Path role : directories(roles)) {
      Set<String> fragments = coveredFragments(role.resolve("eval"));
      fragments.addAll(declared.fragmentsOf(role.getFileName().toString()));
      Map<String, List<String>> texts = textsOf(role);
      texts.forEach((name, lines) -> findings.addAll(uncovered(name, lines, fragments)));
      findings.addAll(stale(role.getFileName().toString(), fragments, texts.values()));
    }
    return Measurement.of(findings);
  }

  private static Map<String, List<String>> textsOf(Path role) {
    Map<String, List<String>> texts = new LinkedHashMap<>();
    for (String text : TEXTS) {
      if (Files.exists(role.resolve(text))) {
        texts.put(role.getFileName() + "/" + text, MasterRulesFitness.lines(role.resolve(text)));
      }
    }
    return texts;
  }

  static List<String> uncovered(String text, List<String> lines, Set<String> fragments) {
    return lines.stream()
        .filter(MasterRulesFitness::isRule)
        .filter(line -> fragments.stream().noneMatch(spaced(line)::contains))
        .map(line -> text + ": " + line.strip())
        .toList();
  }

  static List<String> stale(String role, Set<String> fragments, Iterable<List<String>> texts) {
    List<String> rules = new ArrayList<>();
    for (List<String> lines : texts) {
      lines.stream()
          .filter(MasterRulesFitness::isRule)
          .map(BriefRuleCasesFitness::spaced)
          .forEach(rules::add);
    }
    return fragments.stream()
        .filter(fragment -> rules.stream().noneMatch(rule -> rule.contains(fragment)))
        .map(fragment -> role + "/eval: covers names no rule line: " + fragment)
        .toList();
  }

  static List<String> coversOf(String caseYaml) {
    Object root = new Yaml(new SafeConstructor(new LoaderOptions())).load(caseYaml);
    if (!(root instanceof Map<?, ?> map) || !(map.get("covers") instanceof List<?> covers)) {
      return List.of();
    }
    return covers.stream().map(fragment -> spaced(String.valueOf(fragment))).toList();
  }

  private static Set<String> coveredFragments(Path eval) {
    Set<String> fragments = new TreeSet<>();
    for (Path file : files(eval)) {
      try {
        fragments.addAll(coversOf(Files.readString(file)));
      } catch (IOException e) {
        throw new UncheckedIOException("cannot read " + file, e);
      }
    }
    return fragments;
  }

  private static String spaced(String text) {
    return text.strip().replaceAll("\\s+", " ");
  }

  private static List<Path> directories(Path folder) {
    return listing(folder).filter(Files::isDirectory).sorted().toList();
  }

  private static List<Path> files(Path folder) {
    return listing(folder).filter(file -> file.toString().endsWith(".yml")).sorted().toList();
  }

  private static Stream<Path> listing(Path folder) {
    if (!Files.isDirectory(folder)) {
      return Stream.empty();
    }
    try (Stream<Path> children = Files.list(folder)) {
      return children.toList().stream();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + folder, e);
    }
  }
}
