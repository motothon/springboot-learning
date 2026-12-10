# Top page

A browser open to the app shows the lesson list. Each item links to a lesson page.

## Sub-features

- `c05-lesson-list` requires `GET /` to be 200 HTML, at least one `li` inside `id="lesson-list"`, a `/lessons/{id}` link in each `li`, and HTTP 200 from each of those links.
- `c07-port` requires `server.port=8080` in `application.properties` and a run port other than 8080.

## How to get to it (user POV)

- Start the app with `mvnw.cmd spring-boot:run`.
- Open `http://localhost:8080`.
- To change the port, edit `server.port` and open `http://localhost:` plus that port.

## Driving it with curl and bash

Preconditions:

- `run.sh --suite http` has printed `ready`.
- The port is the one in `verification-artifacts/.run/server.port`.

- **Lesson list.** Run `curl -D - http://127.0.0.1:<port>/`. Status is 200, the content type contains `text/html`, and `id="lesson-list"` contains one or more `li` elements. Run `curl -D - http://127.0.0.1:<port>/lessons/<id>` for each link. Each status is 200. Evidence is `http/root.body` and `http/lesson-*.body`.
- **Configured port.** Read `src/main/resources/application.properties`. The line is `server.port=8080`. The curl port is not 8080.

## Gotchas

- Count `li` elements inside `id="lesson-list"`. A `link` tag does not count. Zero items fails. One item with a live `/lessons/{id}` link passes.
- A lesson link that returns 404 fails C05.
- The skill never binds 8080 unless you pass `--port 8080` and that port is free. That run fails C07.
