# ServerSieve

Lightweight replacement for Velocity's built-in `/server` command. Control which servers each role can see in `/server` (and tab completion) independently of which servers they can join.

## Requirements

- **Velocity** 4.4.1+
- **Java** 25+

## Installation

1. Download `ServerSieve-<version>.jar` from [Releases](https://github.com/AdrianJoeK/ServerSieve/releases) (or build from source with `./gradlew build`).
2. Drop the JAR into your Velocity proxy's `plugins/` folder.
3. Start Velocity to generate `plugins/serversieve/config.yml` and `plugins/serversieve/messages.yml`.
4. Configure your roles and server visibility/join rules, then run `/serversieve reload`.

## Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/server` (and configured aliases) | Lists servers visible to the player | None |
| `/server <target>` | Connects the player to `<target>` if permitted | Role `join: true` |
| `/<server>` | Direct server shortcut (when `register-server-shortcuts: true`) | Role `visible: true` or `join: true` |
| `/serversieve reload` | Reloads configs, syncs servers, and re-registers commands (console & in-game) | `serversieve.command.reload` |

## Permissions

| Permission | Description |
| --- | --- |
| `serversieve.role.<role>` | Assigns a role defined in `config.yml` (e.g. `serversieve.role.player`, `serversieve.role.admin`).|
| `serversieve.command.reload` | Allows running `/serversieve reload`. |
| `serversieve.bypass.cooldown` | Bypasses `cooldown-seconds` when switching servers. |

## Configuration

### `config.yml`

- `roles` - List of role names. Each entry creates `serversieve.role.<role>`.
- `aliases` - Extra aliases for `/server` (default: `servers`).
- `register-server-shortcuts` - Registers `/<server>` commands for every live Velocity server.
- `hide-command-if-no-access` - Hides `/server` from players who have zero visible or joinable servers.
- `cooldown-seconds` - Cooldown in seconds between successful switches (`0` disables).
- `new-server-defaults` - Default `visible`/`join` values applied when a new server is detected.
- `servers` - Auto-populated per-server `display-name` (supports MiniMessage) and role rules. Reorder entries here to change the `/server` list display order. Removed servers are preserved in the file, logged as a warning, and ignored at runtime.

### `messages.yml`

All messages support [MiniMessage](https://docs.advntr.dev/minimessage/format.html). Set any message to `""` to suppress it.

| Placeholder | Available In | Description |
| --- | --- | --- |
| `<name>` | `list-entry`, `list-entry-current` | Raw Velocity server name |
| `<display>` | `list-entry`, `list-entry-current`, `already-connected`, `connecting` | Server `display-name` parsed as MiniMessage (falls back to raw name) |
| `<count>` | `list-entry`, `list-entry-current`, `reloaded` | Connected player count (or total detected servers on reload) |
| `<input>` | `not-found` | Raw user input (escaped/unparsed) |
| `<seconds>` | `cooldown` | Remaining cooldown in seconds |
