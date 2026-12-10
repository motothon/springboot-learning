register C05 http app check_c05 "GET / is the empty lesson list"
register C06 http app check_c06 "GET /api/hello matches the hello JSON"
register C07 http app check_c07 "configured port is 8080 and this run uses another port"
register C08 http app check_c08 "GET /nope is a 404 JSON body"

check_c05() {
  http_get / root
  local needle_id needle_empty absent
  needle_id=$(policy_get topNeedleId)
  needle_empty=$(policy_get topNeedleEmpty)
  absent=$(policy_get topAbsent)
  local status_ok=0 ctype_ok=0 has_ok=0 absent_ok=0
  expect_status "$HTTP_STATUS" 200 && status_ok=1
  [[ $HTTP_CTYPE == *text/html* ]] && ctype_ok=1
  expect_html_has "$HTTP_BODY_FILE" "$needle_id" "$needle_empty" && has_ok=1
  if grep -F -q -- "$absent" "$HTTP_BODY_FILE"; then
    absent_ok=0
  else
    absent_ok=1
  fi
  local actual="status=${HTTP_STATUS} ctype=${HTTP_CTYPE} has=${has_ok} absent_li=${absent_ok}"
  local expected="200 text/html with lesson-list and the empty message, no li"
  if [[ $status_ok -eq 1 && $ctype_ok -eq 1 && $has_ok -eq 1 && $absent_ok -eq 1 ]]; then
    record C05 pass "$expected" "$actual" "http/root.body" "" "curl /" "$HTTP_STATUS"
  else
    record C05 fail "$expected" "$actual" "http/root.body" "" "curl /" "$HTTP_STATUS"
  fi
}

check_c06() {
  http_get /api/hello hello
  local expected status_ok=0 ctype_ok=0 body_ok=0
  expected=$(policy_get helloBody)
  expect_status "$HTTP_STATUS" 200 && status_ok=1
  [[ $HTTP_CTYPE == *application/json* ]] && ctype_ok=1
  expect_body_eq "$HTTP_BODY_FILE" "$expected" && body_ok=1
  local actual="status=${HTTP_STATUS} ctype=${HTTP_CTYPE} body_eq=${body_ok}"
  if [[ $status_ok -eq 1 && $ctype_ok -eq 1 && $body_ok -eq 1 ]]; then
    record C06 pass "$expected" "$actual" "http/hello.body" "" "curl /api/hello" "$HTTP_STATUS"
  else
    record C06 fail "$expected" "$actual" "http/hello.body" "" "curl /api/hello" "$HTTP_STATUS"
  fi
}

check_c07() {
  local default props="$REPO_ROOT/src/main/resources/application.properties"
  default=$(policy_get defaultPort)
  local configured=0 used_other=0
  if grep -E -q "^server\\.port=${default}$" "$props"; then
    configured=1
  fi
  if [[ ${PORT:-} != "$default" ]]; then
    used_other=1
  fi
  local actual="configured=${configured} port=${PORT:-}"
  if [[ $configured -eq 1 && $used_other -eq 1 ]]; then
    record C07 pass "server.port=${default} and run port is not ${default}" "$actual" "application.properties" "" "application.properties" "$default"
  else
    record C07 fail "server.port=${default} and run port is not ${default}" "$actual" "application.properties" "" "application.properties" "${PORT:-}"
  fi
}

check_c08() {
  http_get /nope nope
  local needle status_ok=0 body_ok=0
  needle=$(policy_get notFoundNeedle)
  expect_status "$HTTP_STATUS" 404 && status_ok=1
  grep -F -q -- "$needle" "$HTTP_BODY_FILE" && body_ok=1
  local actual="status=${HTTP_STATUS} has_needle=${body_ok}"
  if [[ $status_ok -eq 1 && $body_ok -eq 1 ]]; then
    record C08 pass "404 and ${needle}" "$actual" "http/nope.body" "" "curl /nope" "$HTTP_STATUS"
  else
    record C08 fail "404 and ${needle}" "$actual" "http/nope.body" "" "curl /nope" "$HTTP_STATUS"
  fi
}
