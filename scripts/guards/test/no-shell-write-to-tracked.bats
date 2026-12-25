hook="$BATS_TEST_DIRNAME/../no-shell-write-to-tracked.sh"

setup() {
  T="$(mktemp -d)"
  git -C "$T" init -q
  mkdir -p "$T/docs"
  printf a >"$T/docs/a.md"
  git -C "$T" add docs/a.md
  cd "$T"
}

teardown() {
  rm -rf "$T"
}

run_cmd() {
  printf '%s' "$1" | "$hook"
}

# scenario: guards/a-redirect-onto-a-tracked-file
# bats test_tags=exit:2
@test "a redirect onto a tracked file is denied, naming the file" {
  run run_cmd 'echo hi > docs/a.md'
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:*docs/a.md* ]] || false
}

# scenario: guards/a-redirect-onto-a-tracked-file
# bats test_tags=exit:2
@test "tee, sed -i, cp and a variable naming a tracked file are denied" {
  for cmd in \
    'echo hi | tee docs/a.md' \
    "sed -i '' s/a/b/ docs/a.md" \
    'cp scratch.txt docs/a.md' \
    'f=docs/a.md; echo hi > "$f"'; do
    run run_cmd "$cmd"
    [ "$status" -eq 2 ]
  done
}

# scenario: guards/a-heredoc-body-is-data
# bats test_tags=exit:2
@test "a heredoc written into a tracked file is denied" {
  run run_cmd $'cat <<\'EOF\' > docs/a.md\nbody > scratch.txt\nEOF'
  [ "$status" -eq 2 ]
}

# scenario: guards/a-write-to-an-untracked-file
# bats test_tags=exit:0
@test "a write to an untracked file, to /dev/null or a read of a tracked file passes" {
  for cmd in 'echo hi > scratch.txt' 'echo hi > /dev/null' 'cat docs/a.md' 'git checkout docs/a.md'; do
    run run_cmd "$cmd"
    [ "$status" -eq 0 ]
    [ -z "$output" ]
  done
}

# scenario: guards/a-new-file-beside-tracked-files
# bats test_tags=exit:2
@test "a new file in a folder holding tracked files is denied, naming the file" {
  run run_cmd 'python3 -c "open('"'"'docs/new/Test.java'"'"', '"'"'w'"'"').write('"'"'x'"'"')"'
  [ "$status" -eq 2 ]
  [[ "$output" == Refused:*docs/new/Test.java* ]] || false
}

# scenario: guards/a-python-write-in-another-spelling
# bats test_tags=exit:2
@test "a Python write by mode keyword, joined path or copy onto a tracked file is denied" {
  for cmd in \
    "python3 -c \"open('docs/a.md', mode='w').write('x')\"" \
    "python3 -c \"import os; open(os.path.join('docs', 'a.md'), 'w')\"" \
    "python3 -c \"import shutil; shutil.copy('scratch.txt', 'docs/a.md')\""; do
    run run_cmd "$cmd"
    [ "$status" -eq 2 ]
  done
}

# scenario: guards/a-write-after-cd
# bats test_tags=exit:2
@test "a write after cd into a tracked folder is denied" {
  run run_cmd 'cd docs && echo hi > a.md'
  [ "$status" -eq 2 ]
}

# scenario: guards/a-write-that-leaves-the-tracked-tree
# bats test_tags=exit:0
@test "a write in a git-ignored path, in a folder with no tracked file or outside the repository passes" {
  printf 'docs/ignored.md\n' >.gitignore
  for cmd in 'echo hi > docs/ignored.md' 'echo hi > fresh/new.md' "echo hi > $T/../gnew-outside.txt"; do
    run run_cmd "$cmd"
    [ "$status" -eq 0 ]
    [ -z "$output" ]
  done
}
