#!/usr/bin/env bash
# Usage: e2e/run.sh [--build] [test.ts ...]   (default: every *.test.ts)
#        E2E_RUN=<dir> drives another server directory instead of run/ (e.g. run-1.18.2/).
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
VIA_PLUGINS=(viaversion viabackwards)
VAULT_URL=https://api.spiget.org/v2/resources/34315/download
ESSENTIALS_VERSION=2.22.0
ECONOMY_PLUGINS=(vault essentialsx luckperms)
SERVER_PID=

fail() { echo "e2e: $*" >&2; exit 1; }

preflight() {
  [[ -d $RUN ]] || fail "no run/ server here; see CLAUDE.md"
  [[ ! -e $BACKUP ]] || fail "$BACKUP exists: a previous run did not restore run/. Check it and move it back."
  ! ss -ltn | grep -q ':25565 ' || fail "something already listens on 25565; stop the dev server first"
}

build_plugin() {
  (cd "$ROOT" && mvn -B -q package -DskipTests)
  cp "$ROOT"/UltimateKits-Plugin/target/UltimateKits-*-SNAPSHOT.jar "$RUN/plugins/"
}

server_version() {
  local jar
  jar=$(basename "$(ls "$RUN"/paper-*.jar | head -1)")
  sed -E 's/^paper-(.+)-[0-9]+\.jar$/\1/' <<<"$jar"
}

install_via() {
  local version=$1 project url
  mkdir -p "$CACHE"
  for project in "${VIA_PLUGINS[@]}"; do
    if [[ ! -f $CACHE/$project-$version.jar ]]; then
      url=$(curl -fsS "https://api.modrinth.com/v2/project/$project/version?loaders=%5B%22paper%22%5D&game_versions=%5B%22$version%22%5D" |
        python3 -c 'import sys, json; print(json.load(sys.stdin)[0]["files"][0]["url"])') ||
        fail "no $project build for $version on Modrinth"
      curl -fsSLo "$CACHE/$project-$version.jar" "$url"
    fi
    cp "$CACHE/$project-$version.jar" "$RUN/plugins/e2e-$project.jar"
  done
}

modrinth_url() {
  curl -fsS "https://api.modrinth.com/v2/project/$1/version?loaders=%5B%22paper%22%5D" |
    python3 -c "import sys, json; print(next(v['files'][0]['url'] for v in json.load(sys.stdin) if v['version_number'] == '$2' or '$2' in v['game_versions']))"
}

install_economy() {
  [[ -f $CACHE/vault.jar ]] || curl -fsSL -A e2e -o "$CACHE/vault.jar" "$VAULT_URL"
  [[ -f $CACHE/essentialsx.jar ]] || curl -fsSLo "$CACHE/essentialsx.jar" "$(modrinth_url essentialsx "$ESSENTIALS_VERSION")"
  [[ -f $CACHE/luckperms.jar ]] || curl -fsSLo "$CACHE/luckperms.jar" "$(modrinth_url luckperms "$(server_version)")"
  for plugin in "${ECONOMY_PLUGINS[@]}"; do cp "$CACHE/$plugin.jar" "$RUN/plugins/e2e-$plugin.jar"; done
}

switch_to_offline_mode() {
  cp "$PROPS" "$BACKUP"
  sed -i 's/^online-mode=.*/online-mode=false/; s/^enforce-secure-profile=.*/enforce-secure-profile=false/' "$PROPS"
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
  for project in "${VIA_PLUGINS[@]}"; do rm -f "$RUN/plugins/e2e-$project.jar"; done
  rm -rf "$RUN/plugins/ViaVersion" "$RUN/plugins/ViaBackwards"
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
  [[ -d $E2E/node_modules ]] || (cd "$E2E" && npm ci --silent)
  (cd "$E2E" && node_modules/.bin/tsc) || fail "type check failed"
  $build && build_plugin
  trap restore_run_dir EXIT
  install_via "$(server_version)"
  [[ ${E2E_ECONOMY:-} != 1 ]] || install_economy
  switch_to_offline_mode
  start_server

  run_tests "${tests[@]}" || status=1
  stop_server
  scan_log || status=1
  echo "e2e: $([[ $status == 0 ]] && echo PASSED || echo FAILED), server log in $LOG"
  return $status
}

main "$@"
