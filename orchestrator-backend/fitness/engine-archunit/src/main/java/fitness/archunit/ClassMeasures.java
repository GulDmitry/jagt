package fitness.archunit;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.ToIntFunction;

final class ClassMeasures {

  private static final String ANNOTATED = "annotated";

  private ClassMeasures() {}

  static Measurement measure(FitnessFunction function, List<JavaClass> owners) {
    Map<String, Object> selectors = function.selectors();
    String annotation = String.valueOf(selectors.get(ANNOTATED));
    return switch (String.valueOf(selectors.get("measure"))) {
      case "flag-arguments" -> FlagArguments.measure(owners, annotation);
      case "duplicate-simple-names" -> DuplicateSimpleNames.measure(owners);
      case "static-helpers" -> StaticHelpers.measure(owners, annotation);
      case "constructor-parameters" ->
          widest(function, annotated(owners, selectors), ClassMeasures::constructorWidth);
      case "declared-methods" ->
          widest(function, annotated(owners, selectors), ClassMeasures::declaredMethods);
      case "single-implementer" -> SingleImplementers.measure(annotated(owners, selectors));
      case null, default ->
          Measurement.of(
              annotated(owners, selectors).stream()
                  .filter(type -> !type.isNestedClass())
                  .map(JavaClass::getName)
                  .toList());
    };
  }

  private static List<JavaClass> annotated(List<JavaClass> owners, Map<String, Object> selectors) {
    return owners.stream()
        .filter(type ->
            !(selectors.get(ANNOTATED) instanceof String annotation)
                || type.isMetaAnnotatedWith(annotation))
        .toList();
  }

  private static int constructorWidth(JavaClass type) {
    return type.getConstructors().stream()
        .mapToInt(c -> c.getRawParameterTypes().size())
        .max()
        .orElse(0);
  }

  private static int declaredMethods(JavaClass type) {
    return (int)
        type.getMethods().stream()
            .filter(m ->
                !m.getModifiers().contains(JavaModifier.SYNTHETIC)
                    && !m.getModifiers().contains(JavaModifier.BRIDGE))
            .count();
  }

  private static Measurement widest(
      FitnessFunction function, List<JavaClass> classes, ToIntFunction<JavaClass> size) {
    long limit = function.threshold().limit();
    Map<String, Integer> sizes = new TreeMap<>();
    for (JavaClass type : classes) {
      sizes.put(type.getName(), size.applyAsInt(type));
    }
    List<String> over =
        sizes.entrySet().stream()
            .filter(e -> e.getValue() > limit)
            .map(e -> e.getValue() + " " + e.getKey())
            .toList();
    return new Measurement(
        sizes.values().stream().mapToInt(Integer::intValue).max().orElse(0), over);
  }
}
