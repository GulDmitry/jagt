package dev.jagt.orchestrator.guard;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.guard.check.CommandCheck;
import dev.jagt.orchestrator.guard.check.CommandCheck.Verdict;
import dev.jagt.orchestrator.guard.check.NoShellWriteToTracked;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GuardsTest {

  @Tag("scenario:guards/a-stop-behind-a-wrapper")
  @Tag("scenario:guards/a-wait-that-polls")
  @Tag("scenario:guards/a-redirect-inside-quotes-is-data")
  @Tag("scenario:guards/a-substitution-in-front-of-an-operand-hides-nothing")
  @Tag("scenario:guards/a-deletion-after-cd")
  @Tag("scenario:guards/a-deletion-by-full-path")
  @ParameterizedTest(name = "{0}: {1} judges {2}")
  @CsvSource(
      delimiterString = " ⇒ ",
      quoteCharacter = '¶',
      textBlock =
          """
          wrapped-kill ⇒ no-shared-kill ⇒ ./gradlew --stop ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ timeout --foreground 600 ~/bin/gradle-slot ./gradlew --stop ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ env -u X nice sudo pkill -f gradle ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ sh -c 'timeout 5 killall java' ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ docker kill $(docker ps -q) ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ docker ps -q | xargs -r docker rm -f ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ kill ${SESSION_PID} ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ echo "./gradlew --stop" ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker ps -q --filter label=run=42 | xargs -r docker kill ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ kill 4242 ⇒ passed
          polling-loop ⇒ no-poll-loop ⇒ until [ -f done ]; do sleep 5; done ⇒ refused
          polling-loop ⇒ no-poll-loop ⇒ bash -c "while [ 1 ]; do sleep 1; done" ⇒ refused
          polling-loop ⇒ no-poll-loop ⇒ sudo watch df ⇒ refused
          polling-loop ⇒ no-poll-loop ⇒ sleep 5 ⇒ passed
          polling-loop ⇒ no-poll-loop ⇒ for i in 1 2 3; do sleep 1; done ⇒ refused
          polling-loop ⇒ no-poll-loop ⇒ watch -n 5 df ⇒ refused
          polling-loop ⇒ no-poll-loop ⇒ while [ -f x ]; do echo hi; done ⇒ passed
          polling-loop ⇒ no-poll-loop ⇒ until [ -f done ]; do date; done ⇒ passed
          polling-loop ⇒ no-poll-loop ⇒ echo watch ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker system prune -af ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ docker container prune ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ docker system df ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker image prune ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker container kill $(docker container ls -q) ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ docker kill abc123 ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker ps ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker kill $(docker ps -q --filter label=run=42) ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker ps -q | xargs docker kill ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ docker ps -q | xargs echo ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker ps -q | wc -l ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker ps -q | xargs ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ pkill -f nginx ⇒ passed
          polling-loop ⇒ no-poll-loop ⇒ echo 'while [ 1 ]; do sleep 1; done' ⇒ passed
          polling-loop ⇒ no-poll-loop ⇒ for i in 1; do echo hi; done; sleep 5 ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker --debug system prune ⇒ refused
          wrapped-kill ⇒ no-shared-kill ⇒ docker container ⇒ passed
          wrapped-kill ⇒ no-shared-kill ⇒ docker system ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ git ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd openspec/changes && git rm --cached ../specs/x ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd openspec/changes && find abc-42 -delete ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ git -C . rm -rf openspec/changes ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd openspec/changes && rm -rf abc-42 ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ rm -rf $(pwd) openspec/changes/abc-42 ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ rm -rf openspec/specs/old.md ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd openspec/changes/abc-42 && rm -rf x ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ pushd openspec/changes && rm abc-42 ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd openspec/changes/ && rm abc-42 ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd docs && rm -rf abc-42 ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd openspec/changes && rm -rf ../specs/x ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd openspec/changes && rm /tmp/x ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ cd openspec/changes; cd docs; rm -rf x ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ find openspec/changes -delete ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ find docs -delete ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ find openspec/changes -name x ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ git rm -r openspec/changes/abc-42 ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ git rm --cached docs/x ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ git status ⇒ passed
          change-dir-delete ⇒ no-change-dir-delete ⇒ rmdir openspec/changes/abc-42 ⇒ refused
          change-dir-delete ⇒ no-change-dir-delete ⇒ ls openspec/changes ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ git -c user.name=t commit -m x ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ echo x | tee f ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ git log main..HEAD --oneline 2>&1 >/dev/null ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ echo '>' x ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ git stash ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ git stash list ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ git stash pop ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ git tag v1 ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ git tag -d v1 ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ git tag ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ git tag --list ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ git branch -D old ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ git branch ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ git worktree add ../w ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ git worktree list ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ git -C sub push ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ git -C sub log ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ git --no-pager log ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ git ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ dd if=a of=b ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ curl -o f http://x ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ curl --output f http://x ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ curl --remote-name http://x ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ curl http://x ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ sed --in-place s/a/b/ f ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ sed -n s/a/b/p f ⇒ passed
          reviewer-write ⇒ reviewer-read-only ⇒ cp a b ⇒ refused
          reviewer-write ⇒ reviewer-read-only ⇒ cat a ⇒ passed
          shell-write-by-interpreter ⇒ reviewer-read-only ⇒ python3 -c "open('a.txt', 'w').write('x')" ⇒ refused
          shell-write-by-interpreter ⇒ reviewer-read-only ⇒ perl -pi -e 's/a/b/' f ⇒ refused
          shell-write-by-interpreter ⇒ reviewer-read-only ⇒ sed -i '' s/a/b/ f ⇒ refused
          shell-write-by-interpreter ⇒ reviewer-read-only ⇒ f=notes.md; echo hi > $f ⇒ refused
          shell-write-by-interpreter ⇒ reviewer-read-only ⇒ python3 -c "print(open('a.txt').read())" ⇒ passed
          """)
  void commandGuardJudgesTheParsedCommand(
      String fix, String guard, String command, String verdict, @TempDir Path state) {
    CommandCheck judge =
        new Guards(state, state).named(guard, List.of("SESSION_PID")).orElseThrow();

    boolean refused = judge.judge(command) instanceof Verdict.Refused;

    assertThat(refused).isEqualTo("refused".equals(verdict));
  }

  @Tag("scenario:guards/a-redirect-onto-a-tracked-file")
  @Tag("scenario:guards/a-write-to-an-untracked-file")
  @Tag("scenario:guards/a-new-file-beside-tracked-files")
  @Tag("scenario:guards/a-python-write-in-another-spelling")
  @Tag("scenario:guards/a-write-after-cd")
  @ParameterizedTest(name = "{0}: {1} judges {2}")
  @CsvSource(
      delimiterString = " ⇒ ",
      quoteCharacter = '¶',
      textBlock =
          """
          tracked-write ⇒ no-shell-write-to-tracked ⇒ echo hi > docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ echo hi | tee -a docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -i '' s/a/b/ docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ perl -pi -e 's/a/b/' docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ python3 -c "open('docs/a.md', 'w').write('x')" ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ f=docs/a.md; echo hi > "$f" ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ cp scratch.txt docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ echo hi > scratch.txt ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ echo hi > /dev/null ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ git checkout docs/a.md ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ cat docs/a.md ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ dd if=scratch.txt of=docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ dd if=docs/a.md of=scratch.txt ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ curl -o docs/a.md http://x ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ curl -sSo docs/a.md http://x ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ curl --output docs/a.md http://x ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ curl -o scratch.txt http://x ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ curl -O http://x/docs/a.md ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ curl -s docs/a.md ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -i -e s/a/b/ docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed --in-place s/a/b/ docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -i -e s/a/b/ scratch.txt ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -n s/a/b/p docs/a.md ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -i s/a/b/ scratch.txt docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ git stash ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ git mv docs/a.md docs/b.md ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ mv scratch.txt docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ mv docs/a.md scratch.txt ⇒ passed
          new-file-in-tracked-folder ⇒ no-shell-write-to-tracked ⇒ echo hi > docs/new.md ⇒ refused
          new-file-in-tracked-folder ⇒ no-shell-write-to-tracked ⇒ cp scratch.txt docs/deep/new.md ⇒ refused
          new-file-in-tracked-folder ⇒ no-shell-write-to-tracked ⇒ python3 -c "open('docs/new.md', 'w').write('x')" ⇒ refused
          new-file-in-tracked-folder ⇒ no-shell-write-to-tracked ⇒ echo hi > fresh/new.md ⇒ passed
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "open('docs/a.md', mode='w').write('x')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "open('docs/a.md', 'r+').write('x')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "open('docs/a.md', encoding='utf-8', mode='wb').write(b'x')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "import os; open(os.path.join('docs', 'a.md'), 'w').write('x')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "from pathlib import Path; Path('docs/a.md').open('w').write('x')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "from pathlib import Path; (Path('docs') / 'a.md').write_text('x')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "import shutil; shutil.copy('scratch.txt', 'docs/a.md')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "import shutil; shutil.move('scratch.txt', 'docs/a.md')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "import os; os.rename('scratch.txt', 'docs/a.md')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "import os; os.replace('scratch.txt', 'docs/a.md')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "import fileinput; fileinput.input('docs/a.md', inplace=True)" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "import os; os.open('docs/a.md', os.O_WRONLY)" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3.12 -c "open('docs/a.md', 'w').write('x')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python -c "open('docs/a.md', 'w').write('x')" ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "import sys; open(sys.argv[1], 'w').write('x')" docs/a.md ⇒ refused
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "import sys; open(sys.argv[1], 'w').write('x')" scratch.txt ⇒ passed
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "print(open('docs/a.md', 'rb').read())" ⇒ passed
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "print(open('docs/a.md').read().replace('a', 'w'))" ⇒ passed
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "print(open('docs/a.md').read())" ⇒ passed
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c "print(1)" scratch.txt docs/a.md ⇒ passed
          python-spelling ⇒ no-shell-write-to-tracked ⇒ python3 -c ⇒ passed
          write-after-cd ⇒ no-shell-write-to-tracked ⇒ cd docs && echo hi > a.md ⇒ refused
          write-after-cd ⇒ no-shell-write-to-tracked ⇒ cd docs; python3 -c "open('a.md', 'w').write('x')" ⇒ refused
          write-after-cd ⇒ no-shell-write-to-tracked ⇒ cd docs && echo hi > ../scratch.txt ⇒ passed
          write-after-cd ⇒ no-shell-write-to-tracked ⇒ cd fresh && echo hi > a.md ⇒ passed
          write-after-cd ⇒ no-shell-write-to-tracked ⇒ cd "$unknown" && echo hi > a.md ⇒ passed
          write-after-cd ⇒ no-shell-write-to-tracked ⇒ cd docs && echo hi > /scratch/a.md ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ curl -o ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ export f=docs/a.md; echo hi > $f ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -i docs/a.md ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -i -e s/a/b/ docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -n -i s/a/b/ docs/a.md ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -e docs/a.md -i ⇒ passed
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -i docs/a.md -f s.sed ⇒ refused
          tracked-write ⇒ no-shell-write-to-tracked ⇒ sed -i docs/a.md -e s/a/b/ ⇒ refused
          """)
  void trackedWriteGuardJudgesTheParsedCommand(
      String fix, String guard, String command, String verdict, @TempDir Path repository)
      throws IOException, InterruptedException {
    Files.createDirectories(repository.resolve("docs"));
    Files.writeString(repository.resolve("docs/a.md"), "a");
    new ProcessBuilder("git", "init", "-q", repository.toString()).start().waitFor();
    new ProcessBuilder("git", "-C", repository.toString(), "add", "docs/a.md").start().waitFor();
    CommandCheck judge = new Guards(repository, repository).named(guard, List.of()).orElseThrow();

    boolean refused = judge.judge(command) instanceof Verdict.Refused;

    assertThat(refused).isEqualTo("refused".equals(verdict));
  }

  @Tag("scenario:guards/a-heredoc-body-is-data")
  @Test
  void trackedWriteGuardRefusesHeredocWrittenIntoTrackedFile() {
    CommandCheck judge = new NoShellWriteToTracked("docs/a.md"::equals);

    Verdict verdict = judge.judge("cat <<'EOF' > docs/a.md\nbody > scratch.txt\nEOF");

    assertThat(verdict).isInstanceOf(Verdict.Refused.class);
  }

  @Tag("scenario:guards/a-read-in-another-tree")
  @Tag("scenario:guards/a-read-in-the-tree-of-the-edited-file")
  @ParameterizedTest(name = "{0}: reads {1} and {2} then edits the worktree: {3}")
  @CsvSource(
      delimiterString = " ⇒ ",
      textBlock =
          """
          read-record-by-tree ⇒ main/docs/flow.md ⇒ other/a ⇒ src/Flow.java ⇒ /worktrees/agent/docs/flow.md (AGENTS.md
          read-record-by-tree ⇒ other/a ⇒ other/b ⇒ src/Flow.java ⇒ /worktrees/agent/docs/flow.md (AGENTS.md
          read-record-by-tree ⇒ main/.claude/worktrees/agent/docs/flow.md ⇒ other/a ⇒ src/Flow.java ⇒ Pass[]
          read-record-by-tree ⇒ main/docs/flow.md ⇒ main/.claude/worktrees/agent/docs/flow.md ⇒ src/Flow.java ⇒ Pass[]
          read-record-by-tree ⇒ link/docs/flow.md ⇒ other/a ⇒ src/Flow.java ⇒ Pass[]
          read-record-by-tree ⇒ other/a ⇒ other/b ⇒ docs/Other.md ⇒ Pass[]
          read-record-by-tree ⇒ other/a ⇒ other/b ⇒ src/new/Flow.java ⇒ Pass[]
          read-record-by-tree ⇒ other/a ⇒ other/b ⇒ backlog/Flow.md ⇒ Pass[]
          """)
  void readFirstCountsReadOfTheDocInTheEditedFilesOwnTree(
      String fix, String first, String second, String edited, String expected, @TempDir Path tmp)
      throws IOException {
    Path main = Files.createDirectories(tmp.resolve("main/.git/worktrees/agent"));
    Files.writeString(main.resolve("commondir"), "../..\n");
    Files.writeString(main.resolve("HEAD"), "ref: refs/heads/ABC-42\n");
    Path tree = Files.createDirectories(tmp.resolve("main/.claude/worktrees/agent"));
    Files.writeString(tree.resolve(".git"), "gitdir: " + main + "\n");
    Files.createDirectories(tmp.resolve("main/.claude/rules"));
    Files.createDirectories(tree.resolve(".claude/rules"));
    Files.createDirectories(tree.resolve("docs"));
    Files.createDirectories(tree.resolve("src"));
    Files.createDirectories(tree.resolve("backlog"));
    Files.writeString(
        tree.resolve(".claude/rules/flow.md"),
        """
        ---
        paths:
          - "src/**"
          - "backlog/**"
        ---

        Read **[`docs/flow.md`](../../docs/flow.md)** first.
        """);
    Files.createSymbolicLink(tmp.resolve("link"), tree);
    Path transcript = tmp.resolve("session.jsonl");
    Files.writeString(
        transcript,
        """
        {"name":"Read","input":{"file_path":"%s"}}
        {"name":"Read","input":{"file_path":"%s"}}
        """
            .formatted(tmp.resolve(first), tmp.resolve(second)));
    CommandCheck judge =
        new Guards(tmp, tmp.resolve("state")).named("read-first", List.of()).orElseThrow();

    Verdict verdict = judge.judge(tree.resolve(edited) + "\t" + transcript);

    assertThat(verdict.toString()).contains(expected);
  }

  @Tag("scenario:guards/a-session-read-the-whole-doc")
  @Test
  void readFirstPassesAnEditCarryingNoTranscript(@TempDir Path directory) {
    CommandCheck judge =
        new Guards(directory, directory).named("read-first", List.of()).orElseThrow();

    Verdict verdict = judge.judge(directory.resolve("Flow.java").toString());

    assertThat(verdict).isEqualTo(Verdict.pass());
  }
}
