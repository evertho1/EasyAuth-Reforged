### EasyAuth Reforged for Forge 1.20.1 (first release)
Unofficial Forge port of [EasyAuth](https://github.com/NikitaCartes/EasyAuth) 3.5.2 by NikitaCartes.

- Premium and offline players with the same name are separate players (own UUID, inventory and password); the two can never be online at the same time
- Mod packets sent before `/login` (voice chat and others) are held and delivered after login
- Works with LuckPerms and with Forge fake players (Create deployers, etc.)
- SQLite, MySQL and PostgreSQL drivers load in their own class loader, so they don't clash with other mods
