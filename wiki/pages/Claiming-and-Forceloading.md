# Claiming and Forceloading

## Claiming

A claim is one chunk (16 x 16 blocks, full height) owned by your team.

| Command | |
|---|---|
| `/claim [radius]` | claim the chunk you're in; radius 1 = 3x3, 2 = 5x5... |
| `/unclaim [radius]` | unclaim (officer+ in a party) |
| `/unclaim all` | unclaim everything your team owns (officer+) |
| `/claims` | who owns this chunk, your team's usage and limits |

You can't claim chunks another team owns, or in dimensions the server blacklists (`dimensionBlacklist`, see [[Configuration]]). The largest radius is `maxCommandRadius` (default 5).

You can also claim from [[JourneyMap]].

### Limits

Each player adds to their team's limit:
- **claims:** `maxClaimsPerPlayer` (default 500) x members
- **forceloads:** `maxForceloadsPerPlayer` (default 25) x members

So a team of 3 can claim 1500 chunks and forceload 75 by default.

### Entering and leaving

Walking into someone's claim shows "Entering &lt;team&gt;" above the hotbar, and "Wilderness" when you walk out into unclaimed land. Turn this off with `showEnterMessages`.

## Forceloading

A forceloaded chunk stays loaded (and ticking) even when nobody is near it: farms, machines, Create contraptions.

| Command | |
|---|---|
| `/claims forceload [radius]` | forceload (claims the chunk first if needed) |
| `/claims unforceload [radius]` | stop forceloading |

Forceloading needs officer rank in a party.

### Offline

With `forceloadWhileOffline = true` (default), forceloaded chunks stay loaded while all of the team's members are offline. Set it to `false` and they only load while someone from the team is online.

## Admins

| Command | |
|---|---|
| `/claims admin bypass` | toggle: ignore all claim protection (ops) |
| `/claims admin unclaim [radius]` | remove anyone's claims here (ops) |
