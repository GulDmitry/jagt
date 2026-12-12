package fitness.core.load;

import fitness.core.Section;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class ReservedTree {

  private static final Pattern SUBS = Pattern.compile(" ");

  private static final String LAYOUT =
      """
      technical.maintainability = modularity reusability analysability modifiability testability
      technical.compatibility = co-existence interoperability
      technical.usability = appropriateness-recognisability learnability operability \
      user-error-protection user-interface-aesthetics accessibility
      technical.portability = adaptability installability replaceability
      data.data-quality = accuracy completeness consistency credibility currentness
      security.security = confidentiality integrity non-repudiation accountability authenticity
      operational.performance-efficiency = time-behaviour resource-utilisation capacity
      operational.reliability = maturity availability fault-tolerance recoverability
      """;

  private static final List<Section> SECTIONS = parse();

  private static final Set<String> GOVERNS =
      Set.of(
          "coupling",
          "abstractness-instability",
          "import-direction",
          "complexity",
          "license",
          "accessibility",
          "package-dependency",
          "class-dependency",
          "inheritance",
          "annotation",
          "layer",
          "linter",
          "communication",
          "chaos",
          "security-scan",
          "size",
          "count");

  private ReservedTree() {}

  public static List<Section> sections() {
    return SECTIONS;
  }

  public static Set<String> dimensions() {
    return SECTIONS.stream().map(Section::dimension).collect(Collectors.toSet());
  }

  public static Set<String> characteristics(String dimension) {
    return SECTIONS.stream()
        .filter(section -> section.dimension().equals(dimension))
        .map(Section::characteristic)
        .collect(Collectors.toSet());
  }

  public static Set<String> subcharacteristics(String dimension, String characteristic) {
    return SECTIONS.stream()
        .filter(section -> section.dimension().equals(dimension))
        .filter(section -> section.characteristic().equals(characteristic))
        .map(Section::subcharacteristic)
        .collect(Collectors.toSet());
  }

  public static Set<String> governs() {
    return GOVERNS;
  }

  private static List<Section> parse() {
    return LAYOUT
        .lines()
        .flatMap(line -> {
          int equals = line.indexOf(" = ");
          int dot = line.indexOf('.');
          String dimension = line.substring(0, dot);
          String characteristic = line.substring(dot + 1, equals);
          return SUBS.splitAsStream(line.substring(equals + 3).trim())
              .map(sub -> new Section(dimension, characteristic, sub));
        })
        .toList();
  }
}
