package dev.jagt.orchestrator;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaModifier;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class ClassKinds {

  private ClassKinds() {}

  static Stream<JavaClass> topLevel() {
    return MainClasses.CODE.stream().filter(JavaClass::isTopLevelClass);
  }

  static Set<String> readers(JavaClass type) {
    return MainClasses.CODE.stream()
        .filter(own -> isPartOf(own, type))
        .flatMap(own -> own.getDirectDependenciesToSelf().stream())
        .map(Dependency::getOriginClass)
        .filter(origin -> !isPartOf(origin, type))
        .map(ClassKinds::kind)
        .filter(kind -> !"root".equals(kind))
        .collect(Collectors.toSet());
  }

  static boolean readsPackagePrivatePartner(JavaClass type) {
    return type.getAccessesFromSelf().stream()
        .filter(access -> !isPartOf(access.getTargetOwner(), type))
        .filter(access -> access.getTargetOwner().getPackageName().equals(type.getPackageName()))
        .anyMatch(access ->
            !access.getTargetOwner().getModifiers().contains(JavaModifier.PUBLIC)
                || access
                    .getTarget()
                    .resolveMember()
                    .map(member -> !member.getModifiers().contains(JavaModifier.PUBLIC))
                    .orElse(false));
  }

  static String kind(JavaClass type) {
    String[] packages =
        (type.getPackageName() + ".")
            .replaceFirst("^dev\\.jagt\\.orchestrator\\.?", "")
            .split("\\.", 0);
    if (packages[0].isEmpty()) {
      return "root";
    }
    return "service".equals(packages[0]) && packages.length > 1 && "master".equals(packages[1])
        ? "service/master"
        : packages[0];
  }

  private static boolean isPartOf(JavaClass candidate, JavaClass type) {
    return candidate.getName().equals(type.getName())
        || candidate.getName().startsWith(type.getName() + "$");
  }
}
