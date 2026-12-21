# Changelog

## 1.1.0

No gameplay changes. Existing worlds and configs work as before.

### Added

- **Team API for other mods** (`net.succ.succsclaims.api`, server side only), used by Succs Quests for team quest progress:
  - `SuccsTeams` returns a player's team id, a read-only `TeamInfo` snapshot (id, name, color, personal, members) and a player's last known name.
  - `TeamChangeEvent` is posted on the NeoForge game bus whenever a player moves to another team: creating or joining a party, leaving it, being kicked, or the party being disbanded (one event per member).
- **Docs website** built from `wiki/pages` and published to GitHub Pages. It covers getting started, teams, claiming and forceloading, protection, JourneyMap, the team screen, commands, config, Create/Aeronautics compat, an FAQ, and a page for developers.
- Bug report and feature request issue templates.

### Fixed

- The Maven publication's artifact id is now `succsclaims`. Before, it used the project folder name, which has a space in it.
