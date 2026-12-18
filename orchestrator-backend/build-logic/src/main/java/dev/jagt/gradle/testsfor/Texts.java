package dev.jagt.gradle.testsfor;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class Texts {

  private static final Pattern WORD = Pattern.compile("\\w+");

  private final Path top;
  private final Map<String, String> texts = new HashMap<>();
  private final Map<String, Set<String>> words = new HashMap<>();

  Texts(Path top) {
    this.top = top;
  }

  String of(String file) {
    return texts.computeIfAbsent(file, this::read);
  }

  Set<String> wordsOf(String file) {
    return words.computeIfAbsent(
        file, name -> new HashSet<>(WORD.matcher(of(name)).results().map(m -> m.group()).toList()));
  }

  private String read(String file) {
    try {
      return new String(Files.readAllBytes(top.resolve(file)), StandardCharsets.ISO_8859_1);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }
}
