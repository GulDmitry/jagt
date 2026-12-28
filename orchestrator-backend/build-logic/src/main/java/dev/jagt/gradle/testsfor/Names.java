package dev.jagt.gradle.testsfor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

final class Names {

  private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_.*/-]+");

  private Names() {}

  static Set<String> in(String text) {
    Set<String> names = new HashSet<>();
    TOKEN.matcher(text).results().forEach(token -> names.addAll(suffixesOf(token.group())));
    return names;
  }

  static List<String> suffixesOf(String path) {
    List<String> suffixes = new ArrayList<>();
    String rest = path;
    while (!rest.isEmpty()) {
      suffixes.add(rest);
      int slash = rest.indexOf('/');
      rest = slash < 0 ? "" : rest.substring(slash + 1);
    }
    return suffixes;
  }
}
