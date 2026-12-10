# springboot-learning verification map

Drive the learning app from this map. Run `scripts/doctor.sh`, then `scripts/run.sh --suite all`, then read the new `report.md`. One run owns `verification-artifacts/.run/server.pid`.

## Baseline

- JDK 21, `curl`, `git`, and an executable `mvnw`.
- The app listens on a port from `5671` to `5699`. `8080` stays the README port.
- `policy.json` holds the hello body, the README and AGENTS.md headings, the line limit, and the secret-scan allowlist.
- A proof run does not set the `VERIFY_*` variables. `selftest.sh` uses them.

## Features

- [Build and test](./build-and-test.md) covers `./mvnw -B verify`, Surefire, a clean tree, and the pinned versions.
- [Top page](./top-page.md) covers `GET /` and the configured port.
- [Hello API](./hello-api.md) covers `GET /api/hello` and `GET /nope`.
- [Docs and hygiene](./docs-and-hygiene.md) covers the README, link checks, AGENTS.md, `.gitignore`, the secret scan, and the Maven wrapper.
- [Safety](./safety.md) covers refused ports and teardown.

## Add a lesson

Add the next check id at the end. The last id in this tree is C16, so the next id is C17. Do not reuse an id that was removed. Leave `run.sh`, `scripts/lib/common.sh`, and `scripts/Report.java` unchanged.

1. Add `scripts/checks.d/50-lesson-N.sh`.

```bash
register C17 lesson app check_c17 "lesson N is on the list"

check_c17() {
  http_get / lesson-n
  if expect_status "$HTTP_STATUS" 200 && expect_html_has "$HTTP_BODY_FILE" "lesson-n"; then
    record C17 pass "200 and lesson-n" "status=${HTTP_STATUS}" "http/lesson-n.body" "" "curl /" "$HTTP_STATUS"
  else
    record C17 fail "200 and lesson-n" "status=${HTTP_STATUS}" "http/lesson-n.body" "" "curl /" "$HTTP_STATUS"
  fi
}
```

2. Add `features/lesson-N.md` with the four headings `Sub-features`, `How to get to it (user POV)`, `Driving it with curl and bash`, and `Gotchas`.
3. Put new expected strings in `policy.json` when the check should not hard-code them.
4. `run.sh` loads every `checks.d` file. A later `app` check still gets a server. C16 stops the recorded pid, then starts the server again when a later selected check needs it.

## Later checks

This tree does not implement these yet.

- The top page lists lessons as `li` elements. Update C05 when that page lands.
- `GET /lessons/{id}`
- `GET /api/lessons/{id}/sources`
- `GET /api/greetings/{name}?lang=`
