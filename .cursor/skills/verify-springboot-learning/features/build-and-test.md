# Build and test

`./mvnw -B verify` compiles the app, runs the Surefire suite, and leaves the git worktree clean.

## Sub-features

- `c01-verify` runs `./mvnw -B verify` and requires exit 0.
- `c02-surefire` requires `HomeControllerTest`, `HelloControllerTest`, and `HelloServiceTest`, with failure, error, and skipped counts at 0, and a total of at least 3.
- `c03-clean` requires `git status --porcelain` to be empty after that verify.
- `c04-versions` requires Boot 4.2.0, `java.version` 21, and a running JDK 21.

## How to get to it (user POV)

- In the repository root, run `./mvnw -B verify` or `mvnw.cmd -B verify`.
- Read the Surefire text under `target/surefire-reports/`.
- Run `git status` and `java -version`.

## Driving it with curl and bash

Preconditions:

- The doctor reports JDK 21, `curl`, `git`, and an executable `mvnw`.
- `policy.json` names Boot `4.2.0`, Java `21`, and the three test classes.

- **Verify.** Run `.cursor/skills/verify-springboot-learning/scripts/run.sh --suite build`. C01 records exit 0. The log is `verify.log`.
- **Surefire.** C02 reads `target/surefire-reports/TEST-*.xml` and copies them to `surefire/`. The recorded number is the test total.
- **Clean tree.** C03 runs `git status --porcelain`. The actual value is `empty`.
- **Versions.** C04 reads `pom.xml` and `java -version`.

## Gotchas

- `target/` is gitignored. A verify that only writes there still leaves porcelain empty.
- Untracked files in the worktree fail C03. Commit the skill before expecting `verdict: pass`.
- The three class names are required. Extra tests are allowed when the total stays at least 3.
