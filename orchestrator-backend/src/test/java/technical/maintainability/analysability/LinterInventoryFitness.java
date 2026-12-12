package technical.maintainability.analysability;

import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

public final class LinterInventoryFitness implements Fitness {

  private static final Path GRADLE = Path.of("gradle");
  private static final Set<String> VERDICTS = Set.of("on", "owned", "contradicts", "needs-config");

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Document ruleset = document("pmd/ruleset.xml");
    Set<String> pmdSingles = pmdSingles(ruleset);
    Set<String> checkstyle = names(document("checkstyle/checkstyle.xml"), "module", "name");
    List<String> findings = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    List<String> rows = lines(GRADLE.resolve("linters.tsv"));
    for (String row : rows.subList(1, rows.size())) {
      String[] cells = row.split("\t", -1);
      if (cells.length != 4 || !VERDICTS.contains(cells[2]) || cells[3].isBlank()) {
        findings.add("malformed row: " + row);
      } else {
        Set<String> configured = "pmd".equals(cells[0]) ? pmdSingles : checkstyle;
        findings.addAll(rowFindings(cells, configured, seen));
      }
    }
    for (String rule : names(ruleset, "exclude", "name")) {
      if (!seen.contains("pmd " + rule)) {
        findings.add("excluded without a row: pmd " + rule);
      }
    }
    return Measurement.of(findings);
  }

  private static List<String> rowFindings(
      String[] cells, Set<String> configured, Set<String> seen) {
    List<String> findings = new ArrayList<>();
    String key = cells[0] + " " + cells[1];
    if (!seen.add(key)) {
      findings.add("duplicate row: " + key);
    }
    if ("on".equals(cells[2]) != configured.contains(cells[1])) {
      findings.add("verdict " + cells[2] + " contradicts the config: " + key);
    }
    return findings;
  }

  private static Set<String> pmdSingles(Document ruleset) {
    Set<String> singles = new HashSet<>();
    for (String ref : names(ruleset, "rule", "ref")) {
      if (!ref.endsWith(".xml")) {
        singles.add(ref.substring(ref.lastIndexOf('/') + 1));
      }
    }
    return singles;
  }

  private static Set<String> names(Document document, String tag, String attribute) {
    Set<String> names = new HashSet<>();
    NodeList nodes = document.getElementsByTagName(tag);
    for (int i = 0; i < nodes.getLength(); i++) {
      names.add(((Element) nodes.item(i)).getAttribute(attribute));
    }
    return names;
  }

  private static Document document(String file) {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
      return factory.newDocumentBuilder().parse(GRADLE.resolve(file).toFile());
    } catch (ParserConfigurationException | SAXException e) {
      throw new IllegalStateException("cannot parse " + file, e);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  private static List<String> lines(Path file) {
    try {
      return Files.readAllLines(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }
}
