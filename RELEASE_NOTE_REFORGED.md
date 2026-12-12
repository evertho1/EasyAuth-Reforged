### EasyAuth Reforged 3.6.0 for Forge 1.20.1 (first stable release)
Unofficial Forge port of [EasyAuth](https://github.com/NikitaCartes/EasyAuth) 3.5.2 by NikitaCartes.

#### Security
- If the database can't be read, the player is refused instead of being asked to `/register`. Before, a busy database let someone register over an existing account (port of the upstream fix)
- With LuckPerms, command blocks and other sources without a player no longer get every EasyAuth permission (they could change a player's password)
- `allowed-commands` matches the whole command name, not just its start
- Premium players can't check or change an offline password
- Password hashes no longer show up in logs or chat

#### Fixes
- Premium players can join again when premium and offline identities are not separated ("Invalid player data")
- Fixes a crash in singleplayer and LAN when the mod is also installed on the client
- Fixes the boat moving, the wrong hotbar slot, and missing skin layers before `/login`
- A second connection from the same IPv6 address is no longer refused as "already online"
- If the `world-spawn` dimension in the config is malformed, players are placed in the overworld instead of being kicked
- Messages now show the real numbers (password length, IP limit)
- The "password too long" message says the limit is in bytes (accented letters count as 2 or more)

#### Changes
- New option `delete-unregistered-accounts-after-days` (default 30, 0 disables): accounts with no password and no forced UUID are removed after that many days of the server running (in-game time, not real time). Accounts with a password are never removed
- New configs now default to a 6 hour IP session (`session-timeout`). Existing configs keep their value
- The Mojang lookup and password checks no longer run on the network or main server thread, so a slow Mojang API or many wrong passwords no longer freeze joins or the server
- Less memory use: login data is released when a player leaves or a login is dropped

Still included from the beta: premium and offline players with the same name are separate players, mod packets sent before `/login` are delivered after login, LuckPerms support, and JDBC drivers that don't clash with other mods.
