package dev.jagt.orchestrator.guard.tree;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The path-scoped rule pointers of a tree: each {@code .claude/rules/*.md} names path globs in its
 * front matter and, in its body, the doc to read before touching them.
 */
public record RuleDocs(List<Rule> rules) {

  private static final Pattern GLOB = Pattern.compile("^ {2}- \"?(.*?)\"?$");
  private static final Pattern POINTER = Pattern.compile("\\]\\(\\.\\./\\.\\./([^)#]+)");
  private static final String FENCE = "---";

  public static RuleDocs of(Path tree) throws IOException {
    Path directory = tree.resolve(".claude/rules");
    List<Rule> rules = new ArrayList<>();
    if (!Files.isDirectory(directory)) {
      return new RuleDocs(rules);
    }
    try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, "*.md")) {
      List<Path> sorted = new ArrayList<>();
      files.forEach(sorted::add);
      sorted.sort(null);
      for (Path file : sorted) {
        rules.addAll(rulesOf(Files.readAllLines(file)));
      }
    }
    return new RuleDocs(rules);
  }

  public List<String> docsCovering(String relative) {
    return rules.stream().filter(rule -> rule.covers(relative)).map(Rule::doc).distinct().toList();
  }

  private static List<Rule> rulesOf(List<String> lines) {
    List<String> globs = new ArrayList<>();
    int fences = 0;
    for (String line : lines) {
      if (FENCE.equals(line)) {
        fences++;
        continue;
      }
      Matcher glob = GLOB.matcher(line);
      Matcher pointer = POINTER.matcher(line);
      if (fences == 1 && glob.matches()) {
        globs.add(glob.group(1));
      } else if (fences >= 2 && pointer.find()) {
        return pointing(globs, pointer.group(1));
      }
    }
    return List.of();
  }

  private static List<Rule> pointing(List<String> globs, String doc) {
    return globs.stream().map(glob -> new Rule(glob, doc)).toList();
  }

  /** A rule: the files a glob covers and the doc to read first, from the tree's root. */
  record Rule(String glob, String doc) {

    private static final Map<Character, String> WILDCARDS = Map.of('*', ".*", '?', ".");

    boolean covers(String relative) {
      StringBuilder regex = new StringBuilder();
      for (int i = 0; i < glob.length(); i++) {
        regex.append(translate(glob.charAt(i)));
      }
      return Pattern.compile(regex.toString(), Pattern.DOTALL).matcher(relative).matches();
    }

    private static String translate(char c) {
      return WILDCARDS.getOrDefault(c, Pattern.quote(String.valueOf(c)));
    }
  }
}
