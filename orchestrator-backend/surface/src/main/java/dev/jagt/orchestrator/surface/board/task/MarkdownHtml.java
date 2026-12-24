package dev.jagt.orchestrator.surface.board.task;

import dev.jagt.orchestrator.port.worktree.LineChange;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TableRow;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.CustomBlock;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SourceSpan;
import org.commonmark.node.Text;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.NodeRenderer;
import org.commonmark.renderer.html.HtmlNodeRendererContext;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.renderer.html.HtmlWriter;

/**
 * Markdown as HTML that runs no script and fetches nothing: raw HTML is escaped bar a balanced
 * {@code <details>} section, a link keeps a safe scheme, an image is its alt text.
 */
final class MarkdownHtml {

  private static final List<Extension> TABLES = List.of(TablesExtension.create());
  private static final Parser PARSER =
      Parser.builder().extensions(TABLES).includeSourceSpans(IncludeSourceSpans.BLOCKS).build();

  private MarkdownHtml() {}

  static String render(String markdown) {
    return render(markdown, LineChange.none());
  }

  static String render(String markdown, LineChange change) {
    Node document = PARSER.parse(markdown);
    document.accept(
        new AbstractVisitor() {
          @Override
          public void visit(Image image) {
            StringBuilder alt = new StringBuilder();
            image.accept(
                new AbstractVisitor() {
                  @Override
                  public void visit(Text text) {
                    alt.append(text.getLiteral());
                  }
                });
            image.insertBefore(new Text(alt.toString()));
            image.unlink();
          }
        });
    DetailsBlocks.replace(document, change);
    Set<Node> removed = new HashSet<>();
    change.removed().forEach((line, gone) -> showRemoved(document, line, gone, removed));
    return HtmlRenderer.builder()
        .extensions(TABLES)
        .escapeHtml(true)
        .sanitizeUrls(true)
        .nodeRendererFactory(context -> new DetailsBlocks(context))
        .attributeProviderFactory(_ ->
            (node, tag, attributes) -> {
              if (removed.contains(node)) {
                attributes.put("class", "removed");
              } else if (!"code".equals(tag) && marked(node, change)) {
                attributes.put("class", "changed");
              }
            })
        .build()
        .render(document);
  }

  private static void showRemoved(Node document, int line, List<String> gone, Set<Node> removed) {
    List<String> shown = gone.stream().filter(text -> !text.isBlank()).toList();
    Node before = document.getFirstChild();
    while (before != null && lastLine(before) < line) {
      before = before.getNext();
    }
    for (String text : shown) {
      Paragraph struck = struck(text);
      removed.add(struck);
      if (before == null) {
        document.appendChild(struck);
      } else {
        before.insertBefore(struck);
      }
    }
  }

  private static Paragraph struck(String text) {
    Paragraph struck = new Paragraph();
    struck.appendChild(new Text(text));
    return struck;
  }

  private static int lastLine(Node block) {
    return block.getSourceSpans().stream()
        .mapToInt(SourceSpan::getLineIndex)
        .max()
        .orElse(Integer.MAX_VALUE);
  }

  private static boolean blockLevel(Node node) {
    return switch (node) {
      case Heading _, FencedCodeBlock _, IndentedCodeBlock _, TableRow _, ListItem _ -> true;
      case Paragraph paragraph -> !(paragraph.getParent() instanceof ListItem);
      case null, default -> false;
    };
  }

  private static boolean marked(Node node, LineChange change) {
    Node own = node instanceof ListItem ? node.getFirstChild() : node;
    return blockLevel(node)
        && own != null
        && own.getSourceSpans().stream()
            .anyMatch(span -> change.changed().contains(span.getLineIndex()));
  }

  /**
   * The one raw HTML a document may hold: a top-level {@code <details>} line with an optional
   * {@code <summary>}, closed by a {@code </details>} line. A balanced pair becomes fixed tags; an
   * unpaired line and every other tag stay escaped text.
   */
  private static final class DetailsBlocks implements NodeRenderer {

    private static final Pattern OPEN =
        Pattern.compile("\\s*<details>\\s*(?:<summary>([^<]*)</summary>\\s*)?");
    private static final Pattern CLOSE = Pattern.compile("\\s*</details>\\s*");

    private final HtmlWriter html;

    DetailsBlocks(HtmlNodeRendererContext context) {
      html = context.getWriter();
    }

    /** The opening node of a pair knows whether a line inside it changed or left. */
    static void replace(Node document, LineChange change) {
      List<Node> blocks = new ArrayList<>();
      for (Node block = document.getFirstChild(); block != null; block = block.getNext()) {
        blocks.add(block);
      }
      List<HtmlBlock> open = new ArrayList<>();
      for (Node block : blocks) {
        if (block instanceof HtmlBlock raw && CLOSE.matcher(raw.getLiteral()).matches()) {
          if (!open.isEmpty()) {
            pair(open.removeLast(), raw, change);
          }
        } else if (block instanceof HtmlBlock raw && OPEN.matcher(raw.getLiteral()).matches()) {
          open.add(raw);
        }
      }
    }

    private static void pair(HtmlBlock opening, HtmlBlock closing, LineChange change) {
      int from = firstLine(opening);
      int to = firstLine(closing);
      boolean changed =
          change.changed().stream().anyMatch(line -> line >= from && line < to)
              || change.removed().keySet().stream().anyMatch(line -> line > from && line <= to);
      Matcher summary = OPEN.matcher(opening.getLiteral());
      boolean found = summary.matches();
      String given = found ? summary.group(1) : null;
      swap(opening, new SectionStart(given == null ? "" : given.strip(), changed));
      swap(closing, new SectionEnd());
    }

    private static void swap(HtmlBlock raw, CustomBlock own) {
      own.setSourceSpans(raw.getSourceSpans());
      raw.insertBefore(own);
      raw.unlink();
    }

    private static int firstLine(Node block) {
      return block.getSourceSpans().stream()
          .mapToInt(SourceSpan::getLineIndex)
          .min()
          .orElse(Integer.MAX_VALUE);
    }

    @Override
    public Set<Class<? extends Node>> getNodeTypes() {
      return Set.of(SectionStart.class, SectionEnd.class);
    }

    @Override
    public void render(Node node) {
      html.line();
      if (node instanceof SectionStart start) {
        html.tag("details");
        if (!start.summary.isEmpty()) {
          html.tag("summary", start.changed ? Map.of("class", "changed") : Map.of());
          html.text(start.summary);
          html.tag("/summary");
        }
      } else {
        html.tag("/details");
      }
      html.line();
    }

    private static final class SectionStart extends CustomBlock {
      private final String summary;
      private final boolean changed;

      SectionStart(String summary, boolean changed) {
        super();
        this.summary = summary;
        this.changed = changed;
      }
    }

    private static final class SectionEnd extends CustomBlock {}
  }
}
