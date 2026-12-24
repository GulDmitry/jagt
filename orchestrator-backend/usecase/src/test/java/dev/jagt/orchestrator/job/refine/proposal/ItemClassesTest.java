package dev.jagt.orchestrator.job.refine.proposal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.refine.source.RefineItem;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ItemClassesTest {

  private final ItemClasses classes = new ItemClasses();

  @Test
  @Tag("scenario:refine/an-item-is-classed")
  void keysTheClassBySourceAndTheFirstThreeWordsOfTheSubject() {
    ClassedItem classed =
        classes.of(new RefineItem("review-notes", 5, "ABC-42", "Wrong file, again and again", ""));

    assertThat(classed)
        .isEqualTo(
            new ClassedItem(
                "review-notes-wrong-file-again",
                "other",
                5,
                "ABC-42",
                "review-notes",
                "Wrong file, again and again",
                ""));
  }

  @Test
  void keysTheClassBySourceAloneWhereTheSubjectIsBlank() {
    assertThat(classes.of(new RefineItem("stops", 5, "ABC-42", " ", "")).key()).isEqualTo("stops");
  }

  @ParameterizedTest
  @CsvSource({"leaks a security token,security", "drops data on retry,data", "wrong file,other"})
  void namesSecurityAndDataWhereTheSubjectSaysSo(String subject, String kind) {
    assertThat(classes.of(new RefineItem("review-notes", 5, "ABC-42", subject, "")).kind())
        .isEqualTo(kind);
  }
}
