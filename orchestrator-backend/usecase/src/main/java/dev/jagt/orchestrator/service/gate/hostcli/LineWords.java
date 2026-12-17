package dev.jagt.orchestrator.service.gate.hostcli;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** A line's words, quotes taken off; an unclosed quote keeps its mark on the word it opens. */
final class LineWords {

  private final List<String> done = new ArrayList<>();
  private final List<Character> word = new ArrayList<>();
  private char quote;
  private boolean inWord;

  static List<String> of(String segment) {
    LineWords words = new LineWords();
    segment.chars().forEach(c -> words.read((char) c));
    return words.finish();
  }

  private void read(char c) {
    if (quote == 0) {
      if (c == '\'' || c == '"') {
        quote = c;
        inWord = true;
      } else if (Character.isWhitespace(c)) {
        endWord();
      } else {
        word.add(c);
        inWord = true;
      }
    } else {
      readQuoted(c);
    }
  }

  private void readQuoted(char c) {
    if (c == quote) {
      quote = 0;
    } else {
      word.add(c);
    }
  }

  private void endWord() {
    if (inWord) {
      done.add(text());
      word.clear();
      inWord = false;
    }
  }

  private List<String> finish() {
    if (quote != 0) {
      word.add(0, quote);
    }
    if (inWord) {
      done.add(text());
    }
    return done;
  }

  private String text() {
    return word.stream().map(String::valueOf).collect(Collectors.joining());
  }
}
