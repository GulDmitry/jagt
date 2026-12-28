package dev.jagt.gradle.testsfor;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

record Layout(String backend, Modules modules) {

  static final String ROOT = "root";

  List<String> units() {
    return modules.units();
  }

  boolean hasPropertyTask(String module) {
    return modules.withPropertyTask().contains(module);
  }

  List<String> dependents(String module) {
    return modules.dependents(module);
  }

  String prefix(String module) {
    return module.equals(ROOT) ? "" : ":" + module;
  }

  String testDirectory(String module) {
    return setDirectory(new Located(module, "test")) + "/java";
  }

  String setDirectory(Located at) {
    return within() + (at.module().equals(ROOT) ? "" : at.module() + "/") + "src/" + at.set();
  }

  String unitDirectory(String unit) {
    String directory = within() + (unit.equals(ROOT) ? "" : unit);
    return directory.endsWith("/") ? directory.substring(0, directory.length() - 1) : directory;
  }

  String directory() {
    return backend.isEmpty() ? "." : backend;
  }

  String inBackend(String relative) {
    return within() + relative;
  }

  private String within() {
    return backend.isEmpty() ? "" : backend + "/";
  }

  Optional<String> insideBackend(String path) {
    return path.startsWith(within())
        ? Optional.of(path.substring(within().length()))
        : Optional.empty();
  }

  Optional<Located> locate(String path) {
    String inRoot = within() + "src/";
    if (path.startsWith(inRoot) && path.indexOf('/', inRoot.length()) >= 0) {
      String rest = path.substring(inRoot.length());
      return Optional.of(new Located(ROOT, rest.substring(0, rest.indexOf('/'))));
    }
    return inModule(path);
  }

  private Optional<Located> inModule(String path) {
    if (!path.startsWith(within())) {
      return Optional.empty();
    }
    String rest = path.substring(within().length());
    int src = rest.indexOf("/src/");
    if (src < 0) {
      return Optional.empty();
    }
    String module = rest.substring(0, rest.indexOf('/'));
    String inside = rest.substring(src + "/src/".length());
    if (!modules.names().contains(module) || inside.indexOf('/') < 0) {
      return Optional.empty();
    }
    return Optional.of(new Located(module, inside.substring(0, inside.indexOf('/'))));
  }

  static boolean like(String text, String... globs) {
    for (String glob : globs) {
      String regex =
          Stream.of(glob.split("\\*", -1)).map(Pattern::quote).collect(Collectors.joining(".*"));
      if (text.matches(regex)) {
        return true;
      }
    }
    return false;
  }

  record Located(String module, String set) {}
}
