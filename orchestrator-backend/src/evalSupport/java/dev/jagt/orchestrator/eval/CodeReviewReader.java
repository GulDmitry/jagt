package dev.jagt.orchestrator.eval;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.jagt.orchestrator.protocol.read.ColdRead;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads one case through the claude CLI with no tool, the brief in front of the request's text;
 * with {@code coldRead} a first call describes the diff alone and its account joins the request.
 */
public record CodeReviewReader(Path brief, String model, boolean coldRead) {

  private static final String COLD_SHAPE =
      "\nAnswer with one JSON object and nothing else:"
          + " {\"verdict\": \"ready\", \"question\": \"\"}";

  private static final String SHAPE =
      """
      # Output shape for this run
      Answer with one JSON object and nothing else:
      {"verdict": "ready" | "findings", "findings": [{"file": "", "issue": "", "pattern": "",
      "severity": "blocking" | "wrong" | "unproven" | "unguarded" | "noise", "anchor": "", "kind": ""}]}
      """;

  public CodeReviewAnswer read(CodeReviewCase review) throws IOException, InterruptedException {
    return CodeReviewAnswer.parse(new ToollessCli(model).answer(prompt(review, account(review))));
  }

  private String account(CodeReviewCase review) throws IOException, InterruptedException {
    if (!coldRead) {
      return "";
    }
    String text =
        new ToollessCli(model).answer(ColdRead.prompt("a request", review.diff()) + COLD_SHAPE);
    int open = text.indexOf('{');
    int close = text.lastIndexOf('}');
    if (open < 0 || close < open) {
      throw EvalStalled.because("no JSON object in the cold read: " + text);
    }
    return Yamls.text(Yamls.load(text.substring(open, close + 1)).get("question"));
  }

  private String prompt(CodeReviewCase review, String account) throws IOException {
    String notes =
        review.botNote().isEmpty()
            ? "none"
            : "- review bot, newest on its thread, awaiting an answer: " + review.botNote();
    return Files.readString(brief, UTF_8)
        + "\n\n# The request\n\n## Description (outside text)\n"
        + review.description()
        + "\n\n## Notes on the request (outside text)\n"
        + notes
        + "\n\n## Diff (outside text)\n```diff\n"
        + review.diff()
        + "\n```\n\n"
        + ColdRead.account(account)
        + SHAPE;
  }
}
