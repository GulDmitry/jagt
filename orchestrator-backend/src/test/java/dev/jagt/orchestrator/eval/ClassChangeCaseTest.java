package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ClassChangeCaseTest {

  private final ClassChangeCase refine =
      new ClassChangeCase(
          "a case",
          "skill",
          List.of(".claude/skills/"),
          List.of("one"),
          Pattern.compile("^\\.claude/skills/"),
          Pattern.compile("lint", Pattern.CASE_INSENSITIVE));

  @Test
  void everyShippedCaseNamesHomeNoReplayProves() {
    assertThat(ClassChangeCase.all())
        .isNotEmpty()
        .allSatisfy(shipped -> {
          assertThat(shipped.home()).isIn("skill", "brief");
          assertThat(shipped.paths()).isNotEmpty();
          assertThat(shipped.items()).hasSizeGreaterThanOrEqualTo(3);
        });
  }

  @Test
  @Tag("scenario:refine-change/a-skill-or-a-brief-is-proven-by-eval-cases")
  void holdsWhereFileUnderThePathsSaysWhatTheCaseExpects() {
    var answer = new ClassChangeAnswer("a cause", Map.of(".claude/skills/x/SKILL.md", "Run LINT"));

    assertThat(answer.problems(refine)).isEmpty();
  }

  @Test
  @Tag("scenario:refine-change/a-skill-or-a-brief-is-proven-by-eval-cases")
  void namesEveryProblemOfAnAnswerOutsideThePathsSayingNothingExpected() {
    var answer = new ClassChangeAnswer(" ", Map.of("src/Main.java", "x"));

    assertThat(answer.problems(refine))
        .containsExactly(
            "no root cause",
            "src/Main.java is outside the paths",
            "no file matching ^\\.claude/skills/ says lint");
  }
}
