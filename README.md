## EasyAuth Reforged
### Authentication mod for your Offline/Online Forge 1.20.1 server.

**Unofficial Forge port of [EasyAuth](https://github.com/NikitaCartes/EasyAuth) by NikitaCartes.** This port is not affiliated with the original project: please report bugs of this version [here](https://github.com/evertho1/EasyAuth-Reforged/issues), not on the original.

Players who aren't authenticated can't place blocks, move, type commands or use their inventory. **Server-side only:** players don't need it on their client.

Forge port by [Notreve](https://modrinth.com/user/notreve) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/easyauth-reforged), [Modrinth](https://modrinth.com/mod/easyauth-reforged)

### Features
- Auto login for players who own Minecraft
- Online UUIDs for premium players
- **Premium and offline players with the same name are separate players**, each with their own UUID, inventory and password. The two can never be online at the same time: the account owner takes the name from a session that has not logged in, and is refused if the other one already logged in.
- Sessions: auto login when reconnecting from the same IP
- IP-based account and session limits with exemptions and admin notifications
- UUID management commands: set custom UUID
- Coordinate protection: unauthenticated players wait at spawn
- Prevents "Logged in from another location"
- Mod packets sent before `/login` (voice chat and others) are held and delivered after login
- Works with Forge fake players (Create deployers, etc.)
- Server-side translation
- Support for special characters in password
- Global password
- LuckPerms API and LuckPerms context support
- SQLite, MySQL and PostgreSQL storage (drivers load in their own class loader, so they don't clash with other mods)

Commands and config are the same as the original: see its [wiki](https://github.com/NikitaCartes/EasyAuth/wiki). Options added by this port are in `extended.conf` with comments (`separate-premium-and-offline-identities`, `buffer-custom-packets-until-login`).

### Supported versions
- Forge: Minecraft 1.20.1 (Forge 47 or newer)

The original EasyAuth covers Fabric (Minecraft 1.19.4 - 26.3) and NeoForge (Minecraft 1.21 - 26.3).

### Dependencies
None. LuckPerms is optional.

### Compatibility notes (Forge 1.20.1)
- **Proxies** (Velocity/BungeeCord with Proxy Compatible Forge, BungeeForge, Ambassador): not supported. The server must check accounts itself.
- **Other auth mods** (AuthMe ports, a Fabric EasyAuth through Sinytra Connector): use only one auth mod.
- **Command loggers and Discord console relays** (GriefLogger, Command Logger, Discord Integration): exclude `/login`, `/register`, `/changepassword` and `/account`, or they may store passwords in plain text.
- **Immersive Portals**: known to break the login teleport. Avoid it.
- **Mods that open a screen on join** (Origins and similar): the screen shows before `/login`, and the choice is only applied after login.
- **Bots that are real players** (not `FakePlayer`, like load-test bots): they get stuck on the login screen.
- **Same name, two accounts**: the premium and offline accounts are separate players. Claims, teams, locks, kits and permissions belong to each one, so give OP and LuckPerms permissions by UUID, not by name.
- Only LuckPerms is integrated for permissions. There is no vanish or Floodgate integration on Forge.

### Build
This repository keeps the original multi-version Stonecutter project. The Forge 1.20.1 port lives in the `forge-1.20.1` branch:
```bash
./gradlew :1.20.1-forge:build
```
The jar is `versions/1.20.1-forge/build/libs/easyauth-reforged-forge-1.20.1-<version>.jar`. Only the Forge 1.20.1 target is built and tested in this fork.

### Languages
This mod supports multiple languages.

| Language                                                                | Missing Strings |                              Contributors                               |
|-------------------------------------------------------------------------|:---------------:|:-----------------------------------------------------------------------:|
| Czech <br/>(cs_cz)                                                      |       21        |                        @DavidCZ2051, @Thewest123                        |
| German <br/>(de_de)                                                     |       24        |                                 @X00LA                                  |
| English <br/>(en_gb, en_us)                                             |        0        |                        @samolego, @NikitaCartes                         |
| Spanish <br/>(es_ar, es_cl, es_ec, <br/>es_es, es_mx, es_uy,<br/>es_ve) |        8        |             @Zailer43, @DanielTrejoBorjas, @danielospina-b              |
| French <br/>(fr_fr)                                                     |       19        |                          @Uxzylon, @Sky-NiniKo                          |
| Hungarian <br/>(hu_hu)                                                  |       24        |                             @Bendimester23                              |
| Italian <br/>(it_it)                                                    |       21        |                               @Rizzo1812                                |
| Polish <br/>(pl_pl)                                                     |       21        |                             @LimakXRobczuk                              |
| Brazilian Portuguese <br/>(pt_br)                                       |       12        |                         @luizffgv, @guigiffoni                          |
| Russian <br/>(ru_ru)                                                    |        0        |                     @alphatoasterous, @NikitaCartes                     |
| Slovenian <br/>(sl_si)                                                  |       24        |                                @Kljunas2                                |
| Turkish <br/>(tr_tr)                                                    |        8        |                          @egeesin, @MemoKing34                          |
| Ukrainian <br/>(uk_ua)                                                  |       19        |                           @txlbr, @Y0shioSato                           |
| Vietnamese <br/>(vi_vn)                                                 |        8        |                           @Toibithieunang123                            |
| Chinese <br/>(zh_cn)                                                    |        0        | @Neubulae, @GodGun968, @Sam5440,<br/>@CMJNB, @MyBlueHorizon, @ShadyLeaf |
| Taiwanese Chinese <br/>(zh_tw)                                          |       16        |       @Neubulae, @GodGun968, @Sam5440,<br/>@CMJNB, @MyBlueHorizon       |

A Total of 53 strings are used in the mod

### Contributors

* All credit for EasyAuth goes to @NikitaCartes and its contributors below. This fork only adds the Forge 1.20.1 port, made by [Notreve](https://modrinth.com/user/notreve).

* Many thanks for @samolego, author of SimpleAuth, for his mod, and his permission for creating this fork
  - For Minecraft 1.16 and below you can check [original repository](https://github.com/samolego/SimpleAuth).
* Thanks to @were491 for improvement in a login system
* Thanks to @Nikijaz for implementing MySQL database support
* Thanks to @dmunozv04 for Floodgate support
* Thanks to @Wereii for 1.19.3 support
* Thanks to @martinszelcel for updating for new Mojang's API
* Thanks to @Gamecraft007 for 1.21 support
* Thanks to @virgil698 for implementing IP-limit and UUID management features
* Thanks to @DanielTrejoBorjas for PostgreSQL support
