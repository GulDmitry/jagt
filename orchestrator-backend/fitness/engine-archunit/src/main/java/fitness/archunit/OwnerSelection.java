package fitness.archunit;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.PackageMatcher;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class OwnerSelection {

  private OwnerSelection() {}

  static Predicate<JavaClass> owner(Map<String, Object> selectors, String base) {
    Predicate<JavaClass> selected = type -> !isPackageInfo(type);
    if (selectors.get("interface") instanceof Boolean wanted) {
      selected = selected.and(type -> wanted ? type.isInterface() : isConcrete(type));
    }
    if (selectors.get("assignableTo") instanceof String supertype) {
      String name = qualified(base, supertype);
      selected = selected.and(type -> type.isAssignableTo(name) && !type.getName().equals(name));
    }
    if (selectors.get("package") instanceof String pattern) {
      PackageMatcher matcher = PackageMatcher.of(qualified(base, pattern));
      selected = selected.and(type -> matcher.matches(type.getPackageName()));
    }
    if (selectors.get("except") instanceof String names) {
      selected = selected.and(Predicate.not(excluded(names, base)));
    }
    return selected;
  }

  static Predicate<JavaClass> matches(String entry, String base) {
    return type ->
        entry.contains("..")
            ? PackageMatcher.of(qualified(base, entry)).matches(type.getPackageName())
            : Stream.iterate(
                    Optional.of(type), Optional::isPresent, t -> t.get().getEnclosingClass())
                .anyMatch(t -> entry.equals(t.get().getSimpleName()));
  }

  private static Predicate<JavaClass> excluded(String names, String base) {
    List<String> entries = Pattern.compile(",").splitAsStream(names).toList();
    return type -> entries.stream().anyMatch(entry -> matches(entry, base).test(type));
  }

  private static String qualified(String base, String name) {
    return base.isEmpty() ? name : base + "." + name;
  }

  private static boolean isPackageInfo(JavaClass type) {
    return "package-info".equals(type.getSimpleName());
  }

  private static boolean isConcrete(JavaClass type) {
    return !type.isInterface() && !type.getModifiers().contains(JavaModifier.ABSTRACT);
  }
}
