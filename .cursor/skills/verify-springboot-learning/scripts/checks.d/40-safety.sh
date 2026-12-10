register C15 safety noapp check_c15 "forbidden and in-use ports exit 2 before launch"
register C16 safety app check_c16 "teardown stops only the recorded pid"

check_c15() {
  local script="$SKILL_ROOT/scripts/launch.sh"
  local port code failed=() before=""
  if [[ -f $(pid_file) ]]; then
    before=$(tr -d '[:space:]' < "$(pid_file)")
  fi
  for port in 4813 5613 5614; do
    set +e
    bash "$script" --port "$port" > "$OUT/c15-${port}.log" 2>&1
    code=$?
    set -e
    if [[ $code -ne 2 ]]; then
      failed+=("${port}:exit ${code}")
    fi
  done
  local hold
  hold=$(pick_free_port "${PORT:-}") || hold=""
  if [[ -z $hold ]]; then
    failed+=("no spare port")
  else
    if ! start_holder "$hold"; then
      failed+=("holder ${hold}")
    else
      set +e
      bash "$script" --port "$hold" > "$OUT/c15-in-use.log" 2>&1
      code=$?
      set -e
      if [[ $code -ne 2 ]]; then
        failed+=("${hold}:exit ${code}")
      fi
    fi
    stop_holder || true
  fi
  if [[ -n $before ]]; then
    local after=""
    if [[ -f $(pid_file) ]]; then
      after=$(tr -d '[:space:]' < "$(pid_file)")
    fi
    [[ $after == "$before" ]] || failed+=("pid changed")
  elif [[ -f $(pid_file) ]]; then
    failed+=("pid created")
  fi
  if [[ ${#failed[@]} -eq 0 ]]; then
    record C15 pass "exit 2, no launch" "refused 4813 5613 5614 and an in-use port" "c15-4813.log" "" "launch.sh --port" "2"
  else
    record C15 fail "exit 2, no launch" "${failed[*]}" "c15-4813.log" "" "launch.sh --port" ""
  fi
}

later_app_check() {
  local seen=0 id
  for id in "${CHECK_ORDER[@]}"; do
    if [[ $seen -eq 0 ]]; then
      [[ $id == C16 ]] && seen=1
      continue
    fi
    [[ ${CHECK_NEED[$id]} == app ]] || continue
    if [[ ${VERIFY_SUITE:-all} == all || ${CHECK_SUITE[$id]} == "${VERIFY_SUITE:-all}" ]]; then
      return 0
    fi
  done
  return 1
}

check_c16() {
  local pid port comm decoy_dir decoy comm_now
  pid=$(tr -d '[:space:]' < "$(pid_file)")
  port=$(tr -d '[:space:]' < "$(port_file)")
  comm=$(ps -p "$pid" -o comm= | tr -d '[:space:]')
  [[ -n $comm ]] || comm=java
  decoy_dir=$(mktemp -d)
  cp "$(command -v sleep)" "$decoy_dir/$comm"
  "$decoy_dir/$comm" 180 &
  decoy=$!
  bash "$SKILL_ROOT/scripts/teardown.sh"
  local pid_dead=0 port_free=0 decoy_alive=0
  pid_alive "$pid" || pid_dead=1
  local _
  for _ in $(seq 1 20); do
    if ! port_in_use "$port"; then
      port_free=1
      break
    fi
    sleep 0.25
  done
  if pid_alive "$decoy"; then
    decoy_alive=1
    comm_now=$(ps -p "$decoy" -o comm= | tr -d '[:space:]')
  fi
  kill "$decoy" 2>/dev/null || true
  wait "$decoy" 2>/dev/null || true
  rm -rf "$decoy_dir"
  local relaunch=""
  if later_app_check; then
    if [[ $port_free -eq 1 ]]; then
      PORT=$port
      export PORT
      if bash "$SKILL_ROOT/scripts/launch.sh" --port "$PORT"; then
        relaunch="relaunched"
      else
        relaunch="relaunch-failed"
      fi
    else
      relaunch="relaunch-skipped"
    fi
  fi
  local actual="pid_dead=${pid_dead} port_free=${port_free} decoy_alive=${decoy_alive} decoy_comm=${comm_now:-dead} ${relaunch}"
  if [[ $pid_dead -eq 1 && $port_free -eq 1 && $decoy_alive -eq 1 && ${comm_now:-} == "$comm" && $relaunch != *failed* && $relaunch != *skipped* ]]; then
    record C16 pass "recorded pid gone, port free, same-name process alive" "$actual" "" "" "teardown.sh" "$pid"
  else
    record C16 fail "recorded pid gone, port free, same-name process alive" "$actual" "" "" "teardown.sh" "$pid"
  fi
}
