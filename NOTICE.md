# NOTICE

**EasyAuth Reforged** is an unofficial Forge 1.20.1 fork/backport of
[EasyAuth](https://github.com/NikitaCartes/EasyAuth). It is not affiliated with or endorsed by the
original authors, and bugs in this fork must not be reported to them.

## Credits

- **EasyAuth** — Copyright (c) NikitaCartes, MIT License. https://github.com/NikitaCartes/EasyAuth
- **SimpleAuth** — Copyright (c) samolego, MIT License. https://github.com/samolego/SimpleAuth
  (the project EasyAuth descends from)

The full MIT license text is in [LICENSE](LICENSE) and applies to this fork as well.

## What differs from upstream

Only loader glue was added (Forge entrypoint, `mods.toml`, access transformer, build script for the
`1.20.1-forge` Stonecutter variant). The mod id (`easyauth`), the Java package and the config folder
are unchanged so data stays compatible and upstream changes can be merged.
