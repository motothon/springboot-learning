# Docs and hygiene

The README, AGENTS.md, gitignore, wrapper, and git history match the learning-app contract.

## Sub-features

- `c09-readme` requires the eight startup headings, the Temurin URL, the Git for Windows URL, `mvnw.cmd spring-boot:run`, `http://localhost:8080`, `Ctrl+C`, and `server.port`.
- `c10-links` requires both URLs to return HTTP 200. `--offline` records skipped.
- `c11-agents` requires AGENTS.md at or under 150 lines, the five headings, and the strings `Java 21`, `4.2.0`, and `8080`.
- `c12-gitignore` requires lines `target/` and `verification-artifacts/`.
- `c13-secrets` scans commits reachable from HEAD with `gitleaks` when it is installed, otherwise `git grep -I -i -E`. It does not scan other branches.
- `c14-wrapper` requires `mvnw` mode `100755` and `apache-maven-3.10.2` in `distributionUrl`.

## How to get to it (user POV)

- Read the README headings from installing JDK 21 through running tests.
- Open the Temurin and Git for Windows links.
- Read AGENTS.md before changing the app.
- Clone the repository and run `./mvnw -B verify` without committing `target/`.

## Driving it with curl and bash

Preconditions:

- The doctor can see `git` and `curl`.
- `policy.json` lists the headings, the line limit, and the allowlist.

- **README.** Run `run.sh --suite docs`. C09 searches `README.md` for the headings and the startup strings.
- **Links.** C10 runs `curl -L` against `https://adoptium.net/temurin/releases/?version=21&os=windows` and `https://git-scm.com/download/win`. Both final statuses are 200. `run.sh --offline` records C10 as skipped.
- **AGENTS.md.** C11 counts lines with `wc -l` and searches for the five `##` headings.
- **gitignore.** C12 requires the two directory lines exactly.
- **Secrets.** C13 writes `secret-scan.txt` and records the tool name. It searches commits reachable from HEAD for personal-access-token prefixes, the cloud access-key prefix, and private-key headers. An assignment to password, secret, token, or api_key counts only when the value is a quoted literal of 16 characters or more. Unquoted assignments in `.properties`, YAML, `.env`, and JSON are not detected.
- **Wrapper.** C14 runs `git ls-files -s -- mvnw` and reads `.mvn/wrapper/maven-wrapper.properties`.

## Gotchas

- C10 is on by default. A skipped C10 with no other fail makes the verdict `incomplete`, and `run.sh` still exits 0.
- The allowlist is the empty `MVNW_PASSWORD` reference in `mvnw` and in `mvnw.cmd`. A wrapper line that also contains a token prefix, an access-key prefix, or a private-key header is still a hit.
- `selftest.sh` can point C11, C12, and C13 at temp files. A proof run scans this repository.
