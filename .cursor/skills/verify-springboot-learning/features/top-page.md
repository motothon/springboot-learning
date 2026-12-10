# Top page

A browser open to the app shows an empty lesson list and the sentence `レッスンはまだありません`.

## Sub-features

- `c05-empty-list` requires `GET /` to be 200 HTML with `id="lesson-list"`, the empty sentence, and no `li` elements inside that list.
- `c07-port` requires `server.port=8080` in `application.properties` and a run port other than 8080.

## How to get to it (user POV)

- Start the app with `mvnw.cmd spring-boot:run`.
- Open `http://localhost:8080`.
- To change the port, edit `server.port` and open `http://localhost:` plus that port.

## Driving it with curl and bash

Preconditions:

- `run.sh --suite http` has printed `ready`.
- The port is the one in `verification-artifacts/.run/server.port`.

- **Empty list.** Run `curl -D - http://127.0.0.1:<port>/`. Status is 200, the content type contains `text/html`, the body contains `id="lesson-list"` and `レッスンはまだありません`, and the lesson list contains no `li` elements. Evidence is `http/root.body` and `http/root.headers`.
- **Configured port.** Read `src/main/resources/application.properties`. The line is `server.port=8080`. The curl port is not 8080.

## Gotchas

- The Thymeleaf template contains an `li` for each lesson. The rendered empty list does not. Count `li` elements inside `id="lesson-list"`. A `link` tag does not count.
- When a later change renders lesson `li` elements, update C05. Until then, one `li` inside the list fails the check.
- The skill never binds 8080 unless you pass `--port 8080` and that port is free. That run fails C07.
