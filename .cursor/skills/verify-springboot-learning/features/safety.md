# Safety

The skill refuses a port it must not bind, and teardown stops only the process it started.

## Sub-features

- `c15-refuse-port` requires `4813`, `5613`, `5614`, and any port already in use to exit 2 before a server starts.
- `c16-teardown` requires the recorded pid to die, the port to open, and a second process with the same name to keep running.

## How to get to it (user POV)

- Start and stop the app from the README with `mvnw.cmd spring-boot:run` and Ctrl+C.
- Leave ports `4813`, `5613`, and `5614` unused. Those values are outside this skill's range.

## Driving it with curl and bash

Preconditions:

- No verification server is already recorded in `verification-artifacts/.run/server.pid`.
- A free port remains in `5671` through `5699` for a normal run.

- **Forbidden port.** Run `run.sh --port 4813 --suite safety`. The process exits 2 and prints `refusing port 4813`. Repeat for `5613` and `5614`. `server.pid` is absent and `java -jar` was not started.
- **Busy port.** Occupy a local port, then pass it as `--port`. The same refusal happens. The process that already owns the port keeps running.
- **Teardown.** During `run.sh --suite all`, C16 copies `sleep` to the server's process name, calls `teardown.sh`, and checks that the recorded pid is gone, the port rejects connections, and the copied process is still alive. `teardown.sh` reads `server.pid` and signals that pid.

## Gotchas

- Do not free a forbidden port by binding it. The refusal happens before `launch.sh` opens a socket.
- `teardown.sh` does not use `pkill` or `killall`. A second `sleep`, or a process that shares the server's name, stays up.
- `cleanup.sh` deletes `.run` and keeps `verification-artifacts/<stamp>-<sha>/`.
