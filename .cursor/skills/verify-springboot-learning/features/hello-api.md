# Hello API

`GET /api/hello` returns the greeting JSON. An unknown path returns a 404 JSON body.

## Sub-features

- `c06-hello` requires status 200, `application/json`, and a body equal to `{"message":"Hello, Spring Boot!"}`.
- `c08-not-found` requires `GET /nope` to be 404 and to contain `"status":404`.

## How to get to it (user POV)

- Start the app and open `http://localhost:8080/api/hello` in the browser, or request it with curl.
- Request any path the app does not declare, such as `http://localhost:8080/nope`.

## Driving it with curl and bash

Preconditions:

- The server from `run.sh --suite http` is ready.
- `policy.json` `helloBody` is `{"message":"Hello, Spring Boot!"}`.

- **Hello.** Run `curl -D - http://127.0.0.1:<port>/api/hello`. Status is 200, the content type contains `application/json`, and the body bytes match `helloBody`. Evidence is `http/hello.body`.
- **Missing path.** Run `curl -D - http://127.0.0.1:<port>/nope`. Status is 404 and the body contains `"status":404`. Evidence is `http/nope.body`.

## Gotchas

- The hello comparison is byte for byte. A trailing newline or a changed message fails C06.
- `selftest.sh` points `helloBody` at `Hello, Spring Boot?` and expects C06 to fail. A proof run uses the committed policy file.
- C08 looks for the characters `"status":404`. A body that only says 404 in prose fails the check.
