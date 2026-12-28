package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TextsTest {

  @Test
  void readsEachFileOnceWhenItsTextIsAskedForRepeatedly(@TempDir Path top) throws Exception {
    Files.writeString(top.resolve("FooTest.java"), "class FooTest {}");
    Texts texts = new Texts(top);
    texts.of("FooTest.java");
    Files.writeString(top.resolve("FooTest.java"), "class ChangedTest {}");

    String text = texts.of("FooTest.java");

    assertThat(text).isEqualTo("class FooTest {}");
  }

  @Test
  void splitsTheTextAtEveryNonWordCharacter(@TempDir Path top) throws Exception {
    Files.writeString(top.resolve("FooTest.java"), "Foo bar_1; Foo.Baz");
    Texts texts = new Texts(top);

    assertThat(texts.wordsOf("FooTest.java")).containsExactlyInAnyOrder("Foo", "bar_1", "Baz");
  }
}
