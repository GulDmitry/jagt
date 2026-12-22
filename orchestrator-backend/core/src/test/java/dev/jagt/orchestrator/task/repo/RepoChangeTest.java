package dev.jagt.orchestrator.task.repo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RepoChangeTest {

  private final TestRepoChangeBuilder clean = TestRepoChangeBuilder.repoChange();

  @Test
  void holdsNothingWhereGitFoundNothing() {
    RepoChange.Read read = clean.build();

    assertThat(read.holdsWork()).isFalse();
    assertThat(read.holdsChange()).isFalse();
    assertThat(read.newToShip()).isFalse();
    assertThat(read.uncommitted()).isFalse();
  }

  @Test
  void holdsWorkButNoChangeWhereOnlyAnUntrackedFileExists() {
    RepoChange.Read read = clean.withUntracked(true).build();

    assertThat(read.holdsWork()).isTrue();
    assertThat(read.holdsChange()).isFalse();
    assertThat(read.uncommitted()).isTrue();
    assertThat(read.newToShip()).isTrue();
  }

  @Test
  void holdsChangeWhereOneTrackedFileChanged() {
    RepoChange.Read read = clean.withTrackedChanged(true).build();

    assertThat(read.holdsChange()).isTrue();
    assertThat(read.holdsWork()).isTrue();
  }

  @Test
  void holdsWorkAndChangeButIsNotUncommittedWhereCommitsAreAheadOfTheTarget() {
    RepoChange.Read read = clean.withAheadOfTarget(true).build();

    assertThat(read.holdsWork()).isTrue();
    assertThat(read.holdsChange()).isTrue();
    assertThat(read.uncommitted()).isFalse();
    assertThat(read.newToShip()).isFalse();
  }

  @Test
  void isNewToShipWhereTheRemoteBranchLacksTheHeadThoughNothingIsAheadOfTheTarget() {
    RepoChange.Read read = clean.withUnpublished(true).build();

    assertThat(read.newToShip()).isTrue();
    assertThat(read.holdsWork()).isFalse();
  }

  @Test
  void isWholeWhenReadAndUnseenWhenUnreadable() {
    assertThat(clean.build().isWhole()).isTrue();
    assertThat(clean.unreadable().isWhole()).isFalse();
  }
}
