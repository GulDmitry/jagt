package dev.jagt.orchestrator.stand.realwork;

import dev.jagt.orchestrator.stand.StandFailure;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record RealWorkCorpus(List<RealWorkCase> cases) {

  private static final String RESOURCE = "/realwork/corpus.md";
  private static final Pattern FAMILY = Pattern.compile("# [A-Z]\\. (.+)");
  private static final Pattern CASE = Pattern.compile("## ([A-Z]\\d+)");
  private static final Pattern KEY = Pattern.compile("([a-z]+):\\s*(.*)");

  public static RealWorkCorpus shipped() {
    try (InputStream file = RealWorkCorpus.class.getResourceAsStream(RESOURCE)) {
      if (file == null) {
        throw new StandFailure(RESOURCE + " is not on the stand's classpath");
      }
      return parse(new String(file.readAllBytes(), StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new StandFailure("cannot read " + RESOURCE, e);
    }
  }

  public static RealWorkCorpus parse(String text) {
    List<CaseSection> sections = new ArrayList<>();
    String family = "";
    for (String line : text.lines().map(String::strip).toList()) {
      Matcher heading = FAMILY.matcher(line);
      Matcher opened = CASE.matcher(line);
      Matcher key = KEY.matcher(line);
      if (heading.matches()) {
        family = heading.group(1);
      } else if (opened.matches()) {
        sections.add(new CaseSection(opened.group(1), family));
      } else if (!sections.isEmpty() && key.matches()) {
        sections.getLast().put(key.group(1), key.group(2).strip());
      }
    }
    return new RealWorkCorpus(sections.stream().map(CaseSection::build).toList()).unrepeated();
  }

  public RealWorkCase caseNamed(String id) {
    return cases.stream()
        .filter(one -> one.id().equals(id))
        .findFirst()
        .orElseThrow(() -> new StandFailure("the real-work corpus holds no case " + id));
  }

  /** Each requirement a case names and no spec under the folder holds, after its case. */
  public List<String> unowed(Path specs) {
    SpecTitles titles = new SpecTitles(specs);
    List<String> unowed = new ArrayList<>();
    for (RealWorkCase one : cases) {
      one.owed().stream()
          .filter(owed -> !owed.gap() && !titles.holds(owed))
          .map(owed -> one.id() + " " + owed.capability() + ": " + owed.requirement())
          .forEach(unowed::add);
    }
    return List.copyOf(unowed);
  }

  private RealWorkCorpus unrepeated() {
    Set<String> seen = new HashSet<>();
    for (RealWorkCase one : cases) {
      if (!seen.add(one.id())) {
        throw new StandFailure("the real-work corpus: " + one.id() + " is written twice");
      }
    }
    return this;
  }
}
