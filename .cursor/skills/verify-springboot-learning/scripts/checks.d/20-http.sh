register C05 http app check_c05 "GET / lists lessons and each lesson link returns 200"
register C06 http app check_c06 "GET /api/hello matches the hello JSON"
register C07 http app check_c07 "configured port is 8080 and this run uses another port"
register C08 http app check_c08 "GET /nope is a 404 JSON body"

lesson_li_count() {
  awk '
    BEGIN { inlist = 0; n = 0 }
    {
      line = $0
      if (!inlist && index(line, "id=\"lesson-list\"")) inlist = 1
      if (inlist) {
        rest = line
        while (match(rest, /<li(>|[[:space:]])/)) {
          n++
          rest = substr(rest, RSTART + RLENGTH)
        }
        if (index(line, "</ul>")) inlist = 0
      }
    }
    END { print n + 0 }
  ' "$1"
}

lesson_hrefs() {
  awk '
    BEGIN { inlist = 0 }
    {
      line = $0
      if (!inlist && index(line, "id=\"lesson-list\"")) inlist = 1
      if (!inlist) next
      rest = line
      while (match(rest, /href="\/lessons\/[^"]+"/)) {
        href = substr(rest, RSTART, RLENGTH)
        sub(/^href="/, "", href)
        sub(/"$/, "", href)
        print href
        rest = substr(rest, RSTART + RLENGTH)
      }
      if (index(line, "</ul>")) inlist = 0
    }
  ' "$1"
}

check_c05() {
  http_get / root
  local needle_id li_count hrefs href_count links_ok=1 i=0 href
  needle_id=$(policy_get topNeedleId)
  local status_ok=0 ctype_ok=0 has_ok=0
  expect_status "$HTTP_STATUS" 200 && status_ok=1
  [[ $HTTP_CTYPE == *text/html* ]] && ctype_ok=1
  expect_html_has "$HTTP_BODY_FILE" "$needle_id" && has_ok=1
  li_count=$(lesson_li_count "$HTTP_BODY_FILE")
  hrefs=$(lesson_hrefs "$HTTP_BODY_FILE" || true)
  href_count=0
  if [[ -n $hrefs ]]; then
    href_count=$(printf '%s\n' "$hrefs" | grep -c .)
  fi
  if [[ $href_count -ne $li_count ]]; then
    links_ok=0
  fi
  if [[ $li_count -gt 0 && -n $hrefs ]]; then
    while IFS= read -r href; do
      [[ -n $href ]] || continue
      http_get "$href" "lesson-${i}"
      if ! expect_status "$HTTP_STATUS" 200; then
        links_ok=0
      fi
      i=$((i + 1))
    done <<< "$hrefs"
  fi
  local actual="status=${HTTP_STATUS} ctype=${HTTP_CTYPE} has=${has_ok} li=${li_count} hrefs=${href_count} links=${links_ok}"
  local expected="200 text/html, at least one lesson li, each /lessons/{id} returns 200"
  if [[ $status_ok -eq 1 && $ctype_ok -eq 1 && $has_ok -eq 1 && $li_count -ge 1 && $links_ok -eq 1 ]]; then
    record C05 pass "$expected" "$actual" "http/root.body" "" "curl / and lesson links" "$li_count"
  else
    record C05 fail "$expected" "$actual" "http/root.body" "" "curl / and lesson links" "$li_count"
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
