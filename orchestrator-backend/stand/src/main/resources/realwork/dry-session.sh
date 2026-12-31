#!/bin/bash
# Stands in for the agent in a dry run: a plan, then at the first line said to it one commit on the task's branch and the report that the work is ready.
worktree=$(pwd -P)

post() {
  exec 3<>/dev/tcp/127.0.0.1/@PORT@
  printf 'POST %s HTTP/1.0\r\nHost: 127.0.0.1:@PORT@\r\nContent-Type: application/json\r\nX-Working-Directory: %s\r\nContent-Length: %s\r\n\r\n%s' \
    "$1" "$worktree" "${#2}" "$2" >&3
  cat <&3 >/dev/null
}

report() {
  post /mcp '{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"update_agent_status","arguments":{"status":"'"$1"'","message":"'"$2"'","why":"the dry session reports","switches":{"visualize":"no - one line changes"}'"$3"'}}}'
}

review_read='@REVIEW_READ@'
if [ -n "$review_read" ] && printf '%s\n' "$@" | grep -qx -- '-p' && printf '%s' "$*" | grep -q pipelineStatus; then
  while [ $# -gt 0 ]; do
    if [ "$1" = --settings ]; then
      gate=$(python3 -c 'import json,sys; print(json.loads(sys.argv[1])["hooks"]["PreToolUse"][0]["hooks"][0]["command"])' "$2")
      printf '{"tool_name":"StructuredOutput","tool_input":{}}' | sh -c "$gate" >/dev/null
    fi
    shift
  done
  printf '%s\n' '@REVIEW_READ@'
  exit 0
fi

post /api/agent/session/working ''
printf '# Plan\n\nAdd one line to README.md.\n\n## Acceptance criteria\n\n- [here, own] README.md ends with the new line.\n' >plan.md
printf '# Acceptance\n\nThe dry run checked nothing.\n' >acceptance-report.md
report PLAN_PENDING "one line in README.md"
echo "session planned"
while read -r line; do
  echo "got: $line"
  printf '%s\n' "$line" >>@HEARD@
  if [ -f task_context.md ]; then cat task_context.md >>@HEARD@; fi
  if [ ! -f task_notes.md ]; then
    printf 'dry run\n' >task_notes.md
    echo "A dry run was here." >>README.md
    git -c user.name=agent -c user.email=agent@example.invalid commit -qam "A dry run's change"
    report REVIEW_PENDING "done" '@REQUEST@'
  fi
done
