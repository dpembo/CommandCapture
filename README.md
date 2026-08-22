# CommandCapture

A small Paper plugin that runs configured console commands on a schedule and
writes their captured output to JSON files.

## How it works

`Bukkit.dispatchCommand` normally just runs a command and lets it print to
whatever `CommandSender` you give it. To capture that output, CommandCapture
wraps the real console sender in a dynamic proxy (`CapturingConsoleSender`)
that forwards every call through unchanged — so permissions, normal console
logging, tab completion side effects etc. all behave exactly as if you'd
typed the command yourself — but also copies anything sent via any
`sendMessage(...)` overload (plain `String`, `String[]`, or Adventure
`Component`) into a buffer. That buffer becomes the `lines` array in the
output JSON.

Each write is atomic: content is written to a temp file in the same
directory and then moved into place with `ATOMIC_MOVE`, so nothing reading
the output file ever sees a half-written one. Permissions are set to `0644`
on POSIX filesystems.

## Configuration

`plugins/CommandCapture/config.yml`:

```yaml
settings:
  default-frequency: "60s"
  run-on-startup: true
  pretty-print: true

captures:
  - id: list
    command: "list"
    file: "list.json"
    frequency: "30s"

  - id: tps
    command: "tps"
    file: "tps.json"
    frequency: "5mins"

  - id: plugins
    command: "plugins"
    file: "plugins.json"
    frequency: "1h"
```

- `file` paths are resolved relative to `plugins/CommandCapture/` unless you
  give an absolute path.
- `frequency` accepts human-friendly duration strings: `"30s"`, `"5mins"`,
  `"5 mins"`, `"1h"`, `"1 hour"`, `"1 day"`, etc. Accepted units: `s / sec /
  secs / second / seconds`, `m / min / mins / minute / minutes`, `h / hr /
  hrs / hour / hours`, `d / day / days`. A bare number with no unit is
  treated as seconds. It's optional per-entry; omitted entries fall back to
  `settings.default-frequency`. Set it to `"0s"` to disable scheduling for
  that entry entirely (it's still runnable manually).
- Older configs using a plain numeric `interval-seconds` field still work —
  `frequency` just takes priority if both are present.
- Add as many entries as you like.

### Output format

```json
{
  "id": "list",
  "command": "list",
  "executedAt": "2026-08-22T14:03:11.482Z",
  "lines": [
    "There are 3 of a max of 20 players online: Steve, Alex, Notch"
  ]
}
```

## Commands

| Command                          | Effect                                      |
|-----------------------------------|----------------------------------------------|
| `/commandcapture reload`          | Reloads `config.yml` and reschedules         |
| `/commandcapture list`            | Lists configured captures                    |
| `/commandcapture run <id>`        | Runs one capture immediately                 |

Permission: `commandcapture.admin` (default: `op`).
Aliases: `/cmdcapture`, `/cc`.

## Building

```
mvn clean package
```

Needs network access to Maven Central and `repo.papermc.io`. The jar lands
in `target/CommandCapture-1.0.0.jar`.

Before building, bump `<paper.version>` in `pom.xml` to match the Paper
build you're actually running (currently pinned to
`1.21.4-R0.1-SNAPSHOT` as a placeholder).

## Notes / things worth knowing before relying on this

- Commands run synchronously on the main thread (same as typing them in
  console), so a slow command will hold up the tick same as it always would.
- Multi-line async output — e.g. anything printed to console *after* the
  command handler returns, which some plugins do via their own scheduled
  tasks — won't be captured, since we only intercept `sendMessage` calls made
  during the synchronous dispatch.
- Gson is shaded and relocated to `uk.co.pembo.commandcapture.libs.gson` so
  it can't clash with any other plugin's copy of Gson.
- Invalid `frequency` strings log a warning and fall back to the default
  frequency rather than failing to load.
