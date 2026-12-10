# NOTAS-PORT — EasyAuth Reforged (Forge 1.20.1)

Fork não oficial do EasyAuth (NikitaCartes, MIT) para Forge 1.20.1. Branch local `forge-1.20.1` (a partir de `stonecutter-backport`, 3.5.2). Nada é enviado ao GitHub.

## Feito (fase 1)
- Variante Stonecutter `1.20.1-forge` (`settings.gradle.kts`), constante `forge` em `stonecutter.gradle.kts`.
- `build.forge.gradle.kts`: ModDevGradle legacyforge 2.0.149, Forge `1.20.1-47.4.28`, Mixin 0.8.5 + MixinExtras 0.5.4 (jarJar), refmap `easyauth.refmap.json`, `release 17` (toolchain JDK 21), jar `easyauth-reforged-forge-1.20.1-<versão>.jar`.
- `EasyAuthForge.java` (tudo dentro de `//? if forge`), `META-INF/mods.toml` (`displayTest=IGNORE_SERVER_VERSION`, `[47,)`), AT `accesstransformer/easyauth.1.20.1.cfg` (nomes Mojang).
- Condicionais `neoforge` em integrations/LangConfigV1/StoneCutterUtils agora cobrem `neoforge || forge`.

## Suposições a verificar no 1º build
- Plugin Fletching Table `dev.kikugie.fletching-table.lexforge` existe? Senão, gerar a lista de mixins de outro jeito.
- O ModDevGradle legacy converte o AT de nomes Mojang para SRG?
- DSL `mixin { add(...); config(...) }`; artefato `mixinextras-forge`; fontes compilam em Java 17?

## Lacunas conhecidas (Forge)
- `forcedOfflineUuid` (`AuthEventHandler.onPreLogin`) não é ligado (igual ao NeoForge; no Fabric vem de QUERY_START).
- Sem Floodgate/Vanish/server-translations (stubs, igual ao NeoForge). LuckPerms via API nativa.
- `/reload` recarrega configs via `AddReloadListenerEvent`.

## Próximos passos
1. `./gradlew :1.20.1-forge:clean :1.20.1-forge:build` (JAVA_HOME = JDK 21 Temurin; lento: o Stonecutter configura todos os nós).
2. Corrigir erros (somente builds `clean`).
3. NOTICE.md; boot test em `run-server-test` (gitignore), RCON 25576, porta 25566; grep `FAILED during APPLY|was not applied|Mixin apply failed|Exception`; checar /login /register /auth.
4. Não rodar teste de cliente (fase 2).
