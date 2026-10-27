#!/usr/bin/env bash
# Usage: e2e/run.sh [--build] [test.ts ...]   (default: every *.test.ts)
#        E2E_RUN=<dir> drives another server directory than run/, e.g. run-folia/.
#        E2E_PORT overrides the port the server listens on (default 25599, away from a dev server on 25565).
#        E2E_ECONOMY=1 also installs Vault, EssentialsX and LuckPerms for the run (see economy.ts).
set -euo pipefail

E2E=$(cd "$(dirname "$0")" && pwd)
ROOT=$(dirname "$E2E")
export E2E_RUN=${E2E_RUN:-$ROOT/run}
RUN=$E2E_RUN
CACHE=$E2E/.cache
FIFO=$RUN/console.in
LOG=$RUN/console-e2e.log
PROPS=$RUN/server.properties
BACKUP=$PROPS.e2e-backup
export E2E_PORT=${E2E_PORT:-25599}
VAULT_URL=https://api.spiget.org/v2/resources/34315/download
ESSENTIALS_VERSION=2.20.1
ECONOMY_PLUGINS=(vault essentialsx luckperms)
SERVER_PID=

fail() { echo "e2e: $*" >&2; exit 1; }

preflight() {
  [[ -d $RUN ]] || fail "no server in $RUN; see CLAUDE.md"
  [[ ! -e $BACKUP ]] || fail "$BACKUP exists: a previous run did not restore run/. Check it and move it back."
  ! ss -ltn | grep -q ":$E2E_PORT " || fail "something already listens on $E2E_PORT; stop it or set E2E_PORT"
}

build_plugin() {
  (cd "$ROOT" && mvn -B -q package -DskipTests)
  cp "$ROOT"/UltimateKits-Plugin/target/UltimateKits-*-SNAPSHOT.jar "$RUN/plugins/"
}

server_version() {
  local jar
  jar=$(basename "$(ls "$RUN"/paper-*.jar "$RUN"/folia-*.jar 2>/dev/null | head -1)")
  sed -E 's/^(paper|folia)-(.+)-[0-9]+\.jar$/\2/' <<<"$jar"
}

modrinth_url() {
  curl -fsS "https://api.modrinth.com/v2/project/$1/version?loaders=%5B%22paper%22%5D" |
    python3 -c "import sys, json; print(next(v['files'][0]['url'] for v in json.load(sys.stdin) if v['version_number'] == '$2' or '$2' in v['game_versions']))"
}

install_economy() {
  [[ -f $CACHE/vault.jar ]] || curl -fsSL -A e2e -o "$CACHE/vault.jar" "$VAULT_URL"
  [[ -f $CACHE/essentialsx-$ESSENTIALS_VERSION.jar ]] ||
    curl -fsSLo "$CACHE/essentialsx-$ESSENTIALS_VERSION.jar" "$(modrinth_url essentialsx "$ESSENTIALS_VERSION")"
  cp "$CACHE/essentialsx-$ESSENTIALS_VERSION.jar" "$CACHE/essentialsx.jar"
  [[ -f $CACHE/luckperms.jar ]] || curl -fsSLo "$CACHE/luckperms.jar" "$(modrinth_url luckperms "$(server_version)")"
  for plugin in "${ECONOMY_PLUGINS[@]}"; do cp "$CACHE/$plugin.jar" "$RUN/plugins/e2e-$plugin.jar"; done
}

configure_for_e2e() {
  cp "$PROPS" "$BACKUP"
  sed -i 's/^online-mode=.*/online-mode=false/; s/^enforce-secure-profile=.*/enforce-secure-profile=false/' "$PROPS"
  sed -i "s/^server-port=.*/server-port=$E2E_PORT/; s/^query.port=.*/query.port=$E2E_PORT/" "$PROPS"
}

start_server() {
  rm -f "$FIFO"
  mkfifo "$FIFO"
  exec 3<>"$FIFO"
  (cd "$RUN" && exec ./start.sh <"$FIFO" >"$LOG" 2>&1) &
  SERVER_PID=$!
  for _ in $(seq 180); do
    grep -q 'Done (' "$LOG" 2>/dev/null && return
    kill -0 "$SERVER_PID" 2>/dev/null || fail "server exited during startup, see $LOG"
    sleep 1
  done
  fail "server did not finish starting within 180s, see $LOG"
}

stop_server() {
  [[ -n $SERVER_PID ]] || return 0
  if kill -0 "$SERVER_PID" 2>/dev/null; then
    echo stop >&3
    timeout 90 tail --pid="$SERVER_PID" -f /dev/null || kill "$SERVER_PID"
  fi
  SERVER_PID=
}

restore_run_dir() {
  stop_server
  exec 3>&- 2>/dev/null || true
  rm -f "$FIFO"
  for plugin in "${ECONOMY_PLUGINS[@]}"; do rm -f "$RUN/plugins/e2e-$plugin.jar"; done
  rm -rf "$RUN/plugins/Vault" "$RUN/plugins/Essentials" "$RUN/plugins/LuckPerms"
  [[ -f $BACKUP ]] && mv "$BACKUP" "$PROPS"
  return 0
}

run_tests() {
  local status=0 test
  for test in "$@"; do
    echo "=== $test"
    (cd "$E2E" && timeout 300 node "$test") || status=1
  done
  return $status
}

scan_log() {
  if grep -nE 'SEVERE|Exception|Could not pass event' "$LOG"; then
    echo "e2e: the server log above has errors" >&2
    return 1
  fi
}

main() {
  local build=false tests=() status=0
  for arg in "$@"; do
    if [[ $arg == --build ]]; then build=true; else tests+=("$arg"); fi
  done
  [[ ${#tests[@]} -gt 0 ]] || tests=($(cd "$E2E" && ls *.test.ts))

  preflight
  export E2E_MC_VERSION=$(server_version)
  [[ -d $E2E/node_modules ]] || (cd "$E2E" && npm ci --silent)
  (cd "$E2E" && node_modules/.bin/tsc) || fail "type check failed"
  $build && build_plugin
  trap restore_run_dir EXIT
  [[ ${E2E_ECONOMY:-} != 1 ]] || install_economy
  configure_for_e2e
  start_server

  run_tests "${tests[@]}" || status=1
  stop_server
  scan_log || status=1
  echo "e2e: $([[ $status == 0 ]] && echo PASSED || echo FAILED), server log in $LOG"
  return $status
}

main "$@"
