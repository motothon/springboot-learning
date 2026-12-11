---
name: verify-springboot-learning
description: Drive springboot-learning on a free local port and save check evidence. Use when proving the learning app, its README, or a new lesson check from a JDK 21 checkout.
---

# verify-springboot-learning

Run these commands from the repository root. The scripts save evidence under `verification-artifacts/`. Read `report.md` for the SHA, the verdict, and each check. The verification bot owns the review.

## Launch

Package the jar when `target/*.jar` is missing, then start it on a free port. The skill uses `5671` through `5699`. It leaves `8080` for the README. Ports `4813`, `5613`, and `5614` are refused before any process starts.

```bash
.cursor/skills/verify-springboot-learning/scripts/launch.sh --port 5671
```

`launch.sh` runs `./mvnw -B -DskipTests package` on every start, then runs `java -jar` on that jar. `jar.txt` records the HEAD SHA from that build and whether the worktree was dirty. It writes the pid, start time, and command line under `verification-artifacts/.run/`, and waits up to 30 seconds for `GET /` to return 200. Ready means that response, not only an open socket. If the picked port disappears before the process is ready, it tries one other free port.

`run.sh` calls `launch.sh` itself when the selected checks need the app. A direct `launch.sh` is for a single manual drive.

## Doctor

```bash
.cursor/skills/verify-springboot-learning/scripts/doctor.sh
```

The doctor is read-only. It checks JDK 21, `curl`, `git`, an executable `mvnw`, and one free port in `5671` through `5699`. It records whether `gitleaks` is installed. Missing `gitleaks` is healthy. Exit `0` means the checkout can be driven. Exit `2` means it cannot. Run the doctor again whenever a later command looks wrong.

## Drive

```bash
.cursor/skills/verify-springboot-learning/scripts/doctor.sh
.cursor/skills/verify-springboot-learning/scripts/run.sh --suite all
```

Then open the new `verification-artifacts/<yyyymmddThhmmss>-<sha7>/report.md`.

`run.sh` accepts `--suite build|http|docs|safety|all`, `--port N`, `--offline`, and `--out DIR`. `--suite` selects the name passed to `register`. `all` runs every check. `--offline` marks C10 skipped and leaves the other checks running. A skipped check with no fail makes the verdict `incomplete`.

Exit `0` means no fail. Exit `1` means at least one fail. Exit `2` means the doctor failed or an argument is wrong. A forbidden port or a port that is already in use is exit `2`, and the script does not start a server. The in-use test is a bash `/dev/tcp` connection to `127.0.0.1`.

With the server up, the HTTP checks are:

```bash
curl -D - http://127.0.0.1:5671/
curl -D - http://127.0.0.1:5671/api/hello
curl -D - http://127.0.0.1:5671/nope
```

`GET /` is `200` `text/html` and `id="lesson-list"` contains one or more `li` elements. Each `li` links to `/lessons/{id}`, and that path returns 200. A `link` tag is not an `li`. `GET /api/hello` is `200` `application/json` and the body is exactly `{"message":"Hello, Spring Boot!"}`. `GET /nope` is `404` and the body contains `"status":404`.

Expected strings, headings, the AGENTS.md line limit, and the secret-scan allowlist live in `policy.json`. `known_gap` becomes `fail` only when `strict` is `true`.

Checks live in `scripts/checks.d/*.sh`. Each file calls `register <ID> <suite> <app|noapp> <function> "<description>"`. `run.sh` loads every file. Add a lesson by adding a file. Do not edit `run.sh` to register it.

## Evidence

Each run writes `verification-artifacts/<yyyymmddThhmmss>-<sha7>/`:

- `summary.json` has `sha`, `dirty`, `startedAt`, `commands`, `checks`, `counts`, and `verdict`.
- Each check has `id`, `result`, `expected`, `actual`, `evidence`, and `note`.
- `result` is `pass`, `fail`, `known_gap`, or `skipped`.
- `verdict` is `pass`, `fail`, or `incomplete`. `incomplete` means a check was skipped and none failed.
- `report.md` starts with the SHA and the verdict, then a table of ID, 内容, 合否, 確認方法, 数値, and 証拠, then the `known_gap` and `skipped` reasons.
- `checks.tsv`, `verify.log`, `surefire/`, `http/`, `app.log`, `secret-scan.txt`, and `doctor.txt` sit beside the report.

The HTTP files are the response body and headers. The secret scan records whether it used `gitleaks` or `git grep -I -i -E`. It follows commits reachable from HEAD, not other branches. An assignment counts only when the value is a quoted literal of 16 characters or more. Unquoted assignments in `.properties`, YAML, `.env`, and JSON are not detected. `mvnw` and `mvnw.cmd` lines that only reference the empty `MVNW_PASSWORD` wrapper variable are allowlisted.

Capture the request and the response. A proof run leaves `VERIFY_POLICY`, `VERIFY_HTTP_FIXTURE`, `VERIFY_AGENTS_FILE`, `VERIFY_GITIGNORE_FILE`, and `VERIFY_SECRET_REPO` unset. Those variables exist so `selftest.sh` can pass a bad expectation or a temp file without editing the app.

## Cleanup

```bash
.cursor/skills/verify-springboot-learning/scripts/teardown.sh
.cursor/skills/verify-springboot-learning/scripts/cleanup.sh
```

`teardown.sh` signals the recorded pid only when its start time and command line still match the values `launch.sh` saved. A mismatch is logged and the process is left running. `launch.sh` exits 2 when that pid is still alive, and does not replace the pid file. `cleanup.sh` runs teardown and deletes `.run`. Evidence directories stay. Run teardown after a manual `launch.sh`. `run.sh` already tears the server down before it writes the report.

## Helpers

| Script | Invocation |
| --- | --- |
| `scripts/doctor.sh` | `scripts/doctor.sh` |
| `scripts/launch.sh` | `scripts/launch.sh [--port N]` |
| `scripts/teardown.sh` | `scripts/teardown.sh` |
| `scripts/run.sh` | `scripts/run.sh [--suite NAME\|all] [--port N] [--offline] [--out DIR]` |
| `scripts/selftest.sh` | `scripts/selftest.sh` |
| `scripts/cleanup.sh` | `scripts/cleanup.sh` |
| `scripts/Report.java` | `java scripts/Report.java OUT_DIR POLICY_JSON` |

Paths above are relative to `.cursor/skills/verify-springboot-learning/`. `run.sh` calls `java` on `Report.java` for you. The shared helpers `register`, `http_get`, `expect_status`, `expect_body_eq`, `expect_html_has`, and `record` are in `scripts/lib/common.sh`.

`selftest.sh` proves the checks can fail. It exits `0` when every planted failure is detected. It does not modify application source.
