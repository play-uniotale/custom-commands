# UnioCustomCommands

Custom command aliases and a commands browser UI for Hytale, built on TaleLib.

## Features
- Define command aliases in `config.json`
- Supports multi‑word aliases (e.g., `help home`)
- Forwards all arguments to the target command
- Built‑in permissions per alias
- `/ucc` management command (reload + UI)
- `/commands` UI to browse available commands and send them to chat
- UI editor for aliases (`/ucc ui`)
- Alias self‑loop protection
- Hytale UI styling (Common UI assets)

## Commands
- `/ucc reload` — reloads config and registers new aliases
- `/ucc ui` — open alias manager UI
- `/commands` or `/c` — open commands browser UI

## Permissions
All permissions use the `unio.ucc` prefix:

- `unio.ucc.ucc` — use `/ucc`
- `unio.ucc.commands` — use `/commands` and `/c`
- `unio.ucc.<alias>` — use a specific alias
- `unio.ucc.*` — all UnioCustomCommands permissions

## Config
`config.json` is generated on first run.

Format:
```json
{
  "aliases": {
    "shop": {
      "command": "myshop manager",
      "description": "Opens your shop manager page."
    },
    "pay": {
      "command": "money pay",
      "description": "Pay to another player."
    }
  }
}
```

Notes:
- Aliases are matched by the longest command key (multi‑word supported).
- If an alias is created for a command, the UI lists the alias instead of the original.
- Alias descriptions use the target command’s description when available.

## UI Assets
UI files are in:
```
app/src/main/resources/Common/UI/Custom/
```

Included:
- `aliases.ui` — alias list UI
- `alias_edit.ui` — alias editor UI
- `alias_row.ui` — alias row UI
- `commands.ui` — commands browser UI
- `commands_category_row.ui` — category row UI
- `commands_row.ui` — command card UI
- `commands_section_header.ui` — section header row UI

## Build
Output jar:
```
app/build/libs/UnioCustomCommands-1.0.0.jar
```

## Manifest
Plugin identifier:
```
unio:ucc
```

## Tips
- Use `/commands` to browse commands and click to paste into chat.
- Use `/ucc ui` to create and edit aliases in‑game.
- If you change the config manually, run `/ucc reload`.

## UnioTale
Play on the UnioTale server:

- **IP:** `play.uniotale.com`
