# NOTAS-PORT — EasyAuth Reforged (Forge 1.20.1)

Fork não oficial do EasyAuth (NikitaCartes, MIT) para Forge 1.20.1. Branch local `forge-1.20.1` (a partir de `stonecutter-backport`, 3.5.2). Nada é enviado ao GitHub.

## Estado (2026-12-09): fases 1, 2, 3a, 3b e 3c CONCLUÍDAS; teste manual do usuário APROVADO. Próximo: preparar a publicação (beta)
- Jar: `versions/1.20.1-forge/build/libs/easyauth-reforged-forge-1.20.1-3.5.2.jar` (~22 MB, com libs em jarJar: argon2, bcrypt, leveldb, mixinextras-forge; drivers mysql/postgres/sqlite como recursos em `META-INF/easyauth-jdbc/`; mongodb/hocon sombreados).
- Boot em `run-server-test/` (gitignore): Forge 47.4.28, online-mode=true, RCON 25576, porta 25566: `Done (19–45 s)`, 0 falhas de mixin (`FAILED during APPLY|was not applied|Mixin apply failed|Exception` = 0 ocorrências), configs criadas em `config/EasyAuth/*.conf` (main, extended, storage, technical, translation), `/login /register /auth /account` existem (RCON `help`; `/logout` exige jogador, não aparece no RCON). Parada limpa via RCON `stop`.
- NÃO testado: join de cliente (fase 2), `/reload`, hook de login offline→UUID, Fabric 1.20 após as mudanças (ver "Verificações pendentes").

## Receita Forge 1.20.1 (provada)
Tudo abaixo foi provado por build ou boot test, salvo onde marcado **não verificado**.

**Toolchain (funcionou):** Stonecutter 0.9.2 (settings), Gradle 9.5.1, JDK 21 Temurin como toolchain com `options.release = 17`; plugins `net.neoforged.moddev.legacyforge` 2.0.149, `dev.kikugie.fletching-table.lexforge` 0.1.0-alpha.22 (existe; **exige** os plugins `kotlin("jvm")` 2.4.0 e `com.google.devtools.ksp` 2.3.9, senão: `Mixin annotation processing requires KSP plugin`), Forge `1.20.1-47.4.28`. Config do nó: `versions("1.20.1-forge" to "1.20.1").buildscript("build.forge.gradle.kts")` + constante `forge` (`constants.match(sufixo, "fabric","neoforge","forge")`).
**Esqueleto do `build.forge.gradle.kts`:** `legacyForge { version = "1.20.1-47.4.28"; accessTransformers.from(at); runs{server()}; mods{...} }`; `mixin { add(sourceSets.main, "easyauth.refmap.json"); config("easyauth.mixins.json") }`; `fletchingTable { mixins.create("main"){ mixin("default","easyauth.mixins.json") } }`; `annotationProcessor("org.spongepowered:mixin:0.8.7:processor")` (só compilação; runtime usa o Mixin 0.8.5 do Forge); `compileOnly(annotationProcessor("io.github.llamalad7:mixinextras-common:0.5.4"))` + jarJar `mixinextras-forge:0.5.4`; libs via `jarJar(...){ version{strictly("[v,)"); prefer(v)} }`; `shadowJar` relocando mongodb/hocon e o `jar` unindo o zip do shadow (igual ao build do NeoForge); `tasks.jar { manifest { attributes("MixinConfigs" to "easyauth.mixins.json") } }` (**obrigatório**: Forge 1.20.1 não lê `[[mixins]]` do mods.toml; sem isso os mixins nem carregam). `reobfJar` (automático) gera `build/libs/*.jar` com refmap em SRG (`m_142589_`, etc.) e move o jar "dev" para `build/devlibs`. Filtro no `processResources`: `${refmap}`→`easyauth.refmap.json`, `JAVA_25`→`JAVA_17`; excluir `META-INF/neoforge.mods.toml` e `fabric.mod.json` (e o build do NeoForge agora exclui `META-INF/mods.toml`).
**Access transformer = nomes SRG (provado):** com nomes Mojang (`createFakeProfile`, `file`...) o AT foi ignorado em silêncio e o compile falhou com `createFakeProfile(GameProfile) has protected access` / `file has private access`. Verificação: `javap -p` no `build/moddev/artifacts/forge-1.20.1-47.4.28.jar` (campo `private final file` continuava assim). Nomes SRG vêm de `build/moddev/artifacts/intermediateToNamed.srg` (`grep "ServerStatsCounter/f_.* file"`). AT final: `easyauth.1.20.1.cfg` (classes `$State`, `GameProfileCache$GameProfileInfo` por nome; `m_10038_`, `f_10021_`, `f_12811_` com `public-f`, `f_8924_`, `f_9767_`). Vai para `META-INF/accesstransformer.cfg` (caminho padrão do Forge).
**mods.toml (server-only):** `modLoader="javafml"`, `loaderVersion="[47,)"`, `displayTest="IGNORE_SERVER_VERSION"` dentro de `[[mods]]`, dependências `forge` `[47,)` e `minecraft` `[1.20.1,1.20.2)` com `mandatory=true` e `side="SERVER"`. Cliente vanilla/sem mod: **não verificado** (fase 2).
**Erros encontrados e correção:**
1. `Mixin annotation processing requires KSP plugin` → adicionar kotlin+ksp (acima).
2. `java.lang.StringIndexOutOfBoundsException: Index 41 out of bounds for length 41` no `compileJava`, pilha `org.objectweb.asm.Type.getReturnTypeOffset` ← `SignaturePrinter.<init>` ← `TypeHandleASM.findField` ← `AnnotatedMixinElementHandlerShadow.registerShadow`: **bug do processador de anotações do Mixin 0.8.5** (validação de `@Shadow` de campo com descritor `Lnet/.../ServerPlayer;`). Correção: processador 0.8.7 (somente `annotationProcessor`; não vai no jar).
3. `Unsupported JUMP opcode in initialiser` (`InvalidMixinException`, `ServerPlayerMixin`, fase Apply Initialisers) no boot: Mixin 0.8.5 rejeita salto em inicializador de campo (`x != Y.class`). Correção: mover para método estático `@Unique easyAuth$isCustomPlayer` (mudança em `ServerPlayerMixin`, vale para todas as variantes, semântica idêntica).
4. `NoClassDefFoundError/ClassNotFoundException: org.spongepowered.asm.synthetic.args.Args$1` no boot (aparece em `OldUsersConverter`, mas vem do `@ModifyArgs` do `PlayerListMixin`): limitação conhecida do Forge 1.20.1 (classes sintéticas do Mixin não carregam). Correção: `@WrapOperation` no `teleport(DDDFF)V` **somente na variante forge** (`//? if forge {} else {}` com `/^ ^/` aninhado; as demais variantes ficam com o código original). `grep ModifyArgs` em `src`: só esse arquivo.
5. `LOGGER.atLevel(level)` não existe no slf4j do Forge 1.20.1 (`cannot find symbol` em `EasyLogger`) → `switch` por nível (`error/warn/info/debug/trace`), igual para todas as variantes.
6. `ConfigureProject :1.20.1-forge` demora 7–20 min na 1ª vez (o Stonecutter configura todos os nós; Loom/MDG baixam tudo). Depois, `clean build` do nó leva ~40–90 s com o daemon quente.
7. `Invalid player data` no login offline com LuckPerms (log: `doesn't have data pre-loaded` + NPE em `ForgeConnectionListener.onPlayerLoadFromFile`). Causa: o mixin de login punha `state = READY_TO_ACCEPT`; no Forge 1.20.1 o login offline vai para `NEGOTIATING` (handshake FML e `PlayerNegotiationEvent`, onde o LuckPerms carrega o usuário) e o `tick()` passa depois a `READY_TO_ACCEPT`. Correção: `getReadyState()` devolve `NEGOTIATING` só na variante forge (`//?} elif forge {`). Efeito colateral esperado: o jogador offline agora passa pela mesma checagem de mods/canais que o premium.
8. `java.lang.module.ResolutionException: Modules grieflogger and mysql.connector.j export package com.mysql.cj... ` (antes visto como `org.sqlite`): o servidor nem sobe. Causa: no Forge cada jar é um módulo e o GriefLogger 1.2.4 traz `org.sqlite` e `com.mysql.cj` soltos (sem jarJar), então faixa de versão não resolve. Relocar o sqlite quebraria o JNI (símbolos presos a `org.sqlite`). Correção: os 3 drivers JDBC saem do jarJar, viram recursos `META-INF/easyauth-jdbc/*.jar`, extraídos para `<servidor>/EasyAuth/libs/` e carregados por `URLClassLoader` com pai = platform loader; conexão por `driver.connect(...)`, não `DriverManager` (`storage/database/JdbcDrivers.java`). LevelDB, argon2 e bcrypt continuam em jarJar (nenhum conflito visto).

## Mudanças em arquivos existentes
`settings.gradle.kts` (nó), `stonecutter.gradle.kts` (constante), `integrations/{FabricPermissions,FloodgateApiHelper,VanishIntegration}.java`, `config/LangConfigV1.java`, `utils/StoneCutterUtils.java` (`neoforge || forge`; `ModList` do Forge em `net.minecraftforge.fml`), `utils/EasyLogger.java`, `mixin/ServerPlayerMixin.java`, `mixin/PlayerListMixin.java` (só forge), `build.neoforge.gradle.kts` (exclui mods.toml), `.gitignore`. Novos: `build.forge.gradle.kts`, `EasyAuthForge.java`, `META-INF/mods.toml`, `accesstransformer/easyauth.1.20.1.cfg`, `versions/1.20.1-forge/gradle.properties`, `NOTICE.md`.

## Funcionalidades paradas/ausentes no Forge
- `forcedOfflineUuid` (`AuthEventHandler.onPreLogin`) **não ligado**: no Fabric vem de `ServerLoginConnectionEvents.QUERY_START`; no NeoForge também não existe. Precisa de um mixin/hook próprio se for necessário (fase 2/3: decidir).
- Floodgate, Vanish e server-translations: stubs (igual ao NeoForge). LuckPerms: API nativa quando carregado (não testado).
- `/reload`: `AddReloadListenerEvent` (não testado).
- Aviso inofensivo no boot: `Missing metadata in pack mod:easyauth` (falta `pack.mcmeta`; opcional).

## Verificações pendentes
- Fabric `1.20`: NÃO compilado (`release version 25 not supported`: só há JDK 21 instalado; os builds Fabric/NeoForge exigem JDK 25). Verificação estática: o código gerado pelo Stonecutter em `versions/1.20/build/generated/...` mantém `@ModifyArgs` ativo e o ramo forge comentado. Falta compilar com JDK 25 (Fabric `1.20` e NeoForge) para confirmar que as mudanças compartilhadas (`EasyLogger`, `ServerPlayerMixin`, stubs) não quebraram nada.

## Fase 2 (2026-12-09): join de cliente, `online-mode=true`
Cliente: HeadlessMC, Forge 1.20.1-47.4.28 sem o mod (pack `t18-min`, só hmc-specifics), conta offline. Servidor em `run-server-test` (porta 25566).
- **BUG achado e corrigido** (commit "alias SRG f_143433_"): no 1º join o servidor CAIU (crash report) com `@Shadow field field_29182 was not located in ServerPlayer$1`. Os mixins lazy só aplicam quando a classe carrega (1º jogador), então o boot "limpo" da fase 1 não pegava. Campo sintético `this$0` vira `f_143433_` em runtime no Forge (reobf não remapeia). Correção: `aliases = {"this$0", "f_143433_"}` em `ServerPlayer$1Mixin`. **Lição: mixin só prova no join; testar sempre com jogador.**
- **Teste 1 OK**: `ReforgedTst01` (offline) entra sem "Failed to verify username"; recebe `Use /register <password> <password> to claim this account.`; `/register` -> `You are now authenticated.`; reconecta -> `You have a valid session. No need to log in.` (auto-login por sessão/IP); `/logout` -> `You are not authenticated! Use /login`; `/login` -> authenticated. Não medido: bloqueio de movimento/chat antes do register (só a mensagem de prompt).
- **Teste 2 (nome premium `Notch`/`jeb_`)**: com a config padrão (`prevent-offline-players-with-online-usernames=false`) o offline com nome premium ENTRA como offline (log: `Player Notch has a Mojang account, but UUID mismatch: expected ..., got ...`) e precisaria registrar: quem registrar primeiro "toma" o nome. Com `prevent-offline-players-with-online-usernames=true` (+ `auth reload`) é REJEITADO: `Failed to log in: Invalid session (Try restarting your game and the launcher)`. Recomendação: ligar essa opção em servidor real com premium.
- **Teste 3 OK**: cliente Forge 1.20.1 COM o jar do mod entra e autentica igual (sem mismatch de canal; `IGNORE_SERVER_VERSION` ok). Observação: no cliente com o mod apareceu o `LoadingErrorScreen` do Forge (sem exceção no log; não investigado se é do mod ou do hmc-specifics); "Proceed to main menu" e o join funcionam. Mod é server-only: não instalar no cliente.
- Servidor no Windows: `run.bat` via `Start-Process` falha por aspas; subir com `java @user_jvm_args.txt @libraries/net/minecraftforge/forge/1.20.1-47.4.28/win_args.txt nogui` (RCON `stop` para parar).

## Teste manual do caminho premium (para o usuário)
1. Servidor com `online-mode=true`, mod instalado, config padrão (`premium-auto-login=true` em main.conf).
2. Entrar com o cliente oficial, conta Mojang paga, nome exato da conta.
3. Esperado: entra direto, SEM pedir senha nem /register; `/data get entity @s UUID` ou o log `UUID of player ... is` mostra o UUID ONLINE (o da conta, não o offline `OfflinePlayer:<nome>`); log sem "UUID mismatch".
4. Depois, com a conta offline do mesmo nome (cliente cracked) e `prevent-offline-players-with-online-usernames=true`: deve ser recusado ("Invalid session").
5. Repetir com outro nome não premium (cracked): deve pedir /register.

## Decisão de config (2026-12-09)
- `prevent-offline-players-with-online-usernames` fica `false` (padrão do upstream, decisão do usuário): conta original e pirata com o mesmo nick viram identidades separadas (UUID online x offline). Pendente na fase 3: testar dois jogadores com o mesmo nome online ao mesmo tempo.

## Teste manual do usuário (2026-12-09): correções PENDENTES (só anotadas, código não alterado)

**Requisito (usuário, 2026-12-09):** com o mesmo nick, a conta original entra com UUID online (sem senha) e a pirata com UUID offline (com `/register`), separadas, em qualquer ordem. O comportamento atual está errado e "tem que mudar". Substitui a "Decisão de config" acima (a opção `prevent-...=false` sozinha não entrega isso).

### Correção 1: o nick fica preso ao primeiro tipo de conta que entrou
- **Pirata primeiro (reproduzido pelo usuário, só EasyAuth):** `nottreve_` offline fez `/register`; depois `notreve` offline também; depois `nottreve_` pela conta original (CurseForge) herdou o UUID offline `fcf3576e-8066-3d14-a3c6-08e867b1c383` (o da conta é `e4ebbbd0-dd20-448e-9268-72d5c2f7a0c5`). Causa: o nome fica `online_account=FALSE` e `checkPremium` força offline sem olhar o UUID do cliente.
- **Original primeiro (reproduzido no Atlas LITE):** nome fica `TRUE`, `checkPremium` segue o fluxo vanilla e a pirata leva `Invalid session`.
- **Direção (não testada):** decidir por conexão, comparando `packet.profileId()` com o UUID Mojang do nick, não pela marca guardada no nome (`ServerLoginPacketListenerImplMixin.checkPremium`; guardar o UUID em cache e prever a API da Mojang fora do ar). Quem falsificar o UUID cai na verificação da Mojang e é recusado.
- **Obrigatório junto:** o registro no banco é um só por nome. Separar as duas identidades (senha, `online_account`, sessão por IP) e decidir "é premium" pelo perfil autenticado da conexão. Sem isso a pirata pula a senha (`ServerPlayerMixin.easyAuth$setUsingMojangAccount` / `canSkipAuth`).
- Testar também as duas online ao mesmo tempo (mesmo nome; comandos por nome ficam ambíguos).

### Correção 2: `Invalid player data` no login offline em modpack
- Só aconteceu no pack com vários mods; no servidor só com EasyAuth `notreve` entrou normal. O stack aponta o **LuckPerms**: NPE em `me.lucko.luckperms.forge.listeners.ForgeConnectionListener.onPlayerLoadFromFile` (`doesn't have data pre-loaded`).
- **Causa provável:** `getReadyState()` devolve `READY_TO_ACCEPT` e pula a negociação do Forge, onde o LuckPerms carrega o usuário. Provável correção: `NEGOTIATING` só no Forge 1.20.1 (o mixin é compartilhado com o Fabric). Confirmar no código do Forge e testar com LuckPerms.

### Correção 3 (já conhecida): conflito de sqlite-jdbc com o GriefLogger (servidor não liga).

### Ambientes de teste
- `run-server-test`: só EasyAuth, Forge 47.4.28, `127.0.0.1:25565` (era 25566 e `server-ip` vazio), RCON 25576, `iniciar-servidor.bat` (Java 21). Mundo recriado em 09/12. Banco guarda `nottreve_` e `notreve` como offline com senha. Ficou **ligado** quando o usuário fechou o terminal.
- `..\EasyAuth Reforged\servidor-teste` (Atlas LITE): desligado; GriefLogger e Discord Integration fora; Immersive Portals movido para `mods-removidos`.
- Cliente deve usar `127.0.0.1`, não `localhost` (dá erro `getsockopt`).

## Fase 3a (2026-12-09): correções 2 e 3 FEITAS (a 1, identidade por conexão, continua pendente)
Testes em `run-server-test` (`online-mode=true`, HeadlessMC `t18-min`, contas offline):
- LuckPerms 5.4.102: reproduzido o `Invalid player data`; com o jar novo entra, sem NPE nem aviso de pre-load, `/register` -> `You are now authenticated.` Sem LuckPerms: idem.
- GriefLogger 1.2.4 + architectury 9.2.14 + configlib 1.1.8: reproduzido o `ResolutionException`; com o jar novo `Done`, GriefLogger `Connected to database`, os dois SQLite gravaram o mesmo jogador (`EasyAuth/easyauth.db` e `database.db`).
- MySQL/PostgreSQL: só provado que o driver isolado carrega (porta fechada -> `Connection refused`, fora do jogo). **Sem teste contra servidor real.**
- **Pendência: join travado intermitente** no cliente de teste (3 em ~27 joins com `online-mode=true`; 0 em 9 com `online-mode=false`, amostra pequena demais para concluir). O servidor chega a `NEGOTIATING` e envia o handshake FML (proxy TCP: mesmos bytes de um join bom), o cliente não responde nada e fecha aos 30 s; o 2º clique entraria. Threads dos dois lados ociosas. Suspeita (não provada): travada do próprio cliente. Observar no teste com cliente real; se aparecer, repetir o controle com `online-mode=false` (~20 joins).
- Ambiente deixado: `mods` só com EasyAuth; LuckPerms/GriefLogger/libs em `run-server-test/mods-off`; o banco ganhou jogadores de teste (`LpTst*`, `SqTst*`, `CtrlTst*`, `OffTst*`, `PxTst*`).
- Servidor Atlas LITE (`..\EasyAuth Reforged\servidor-teste`) não foi tocado: falta pôr o jar novo e devolver o GriefLogger (há cópia em `run-server-test/mods-off`).

## Fase 3b (2026-12-09): correção 1 FEITA (identidade decidida por conexão), commit `f37d068`

### Desenho
- Opção nova em `extended.conf`: `separate-premium-and-offline-identities` (padrão `true`; ausente em config antiga = `true`). Só vale com `online-mode=true`, `premium-auto-login=true` e `forced-offline-uuid=false` (`utils/Identity.isSeparated`). Com `false` volta o comportamento do upstream.
- `checkPremium`: nome válido + UUID do cliente = UUID Mojang do nick → autenticação online vanilla; qualquer outra coisa → offline. Cliente com UUID v3 ou sem UUID nem consulta a API (offline direto), salvo com `prevent-offline-players-with-online-usernames=true`. A marca `online_account` não decide mais (só `offline-by-default=true` ainda exige marca `TRUE`; `/auth markAsOnline|Offline` não tem outro efeito neste modo).
- "É premium" = a conexão passou pela autenticação vanilla (`interfaces/ConnectionAuth` no `Connection`), nunca o banco. A conexão premium não grava na entrada do nome: senha, UUID, IP/sessão continuam sendo só da offline. Premium também ignora o bloqueio por tentativas e a checagem de maiúsculas do nick.
- Sem migração de playerdata/stats/advancements offline→online neste modo (senão a original herdava o inventário da pirata).
- Cache nick→UUID: memória + `EasyAuth/mojang-cache.json`, validade `mojang-api-settings.cache-expiry-seconds` (86400); resposta com menos de 60 s é reaproveitada mesmo sem bater. API falhando: usa o cache vencido; sem cache, UUID v4 → autenticação online, v3/sem → offline (com `prevent=true` → online, falha fechada). O `catch` do modo antigo segue a mesma regra.

### Impacto em dados
- Formato do banco igual (uma linha por nick = identidade offline). Bancos existentes continuam; a coluna `uuid` é corrigida para o offline no próximo join offline.
- Conta original que antes jogava com UUID offline (nick marcado `FALSE`) passa a entrar com o UUID online, **sem o inventário antigo** (os arquivos `world/*/<uuid offline>` continuam lá: renomear à mão se quiser). Servidor que migrou de offline e quer a migração automática: opção `false`.
- OP, whitelist, LuckPerms e claims são por UUID: as duas contas têm permissões separadas. `/op nick`, `/whitelist add nick` resolvem para um só dos UUIDs.

### Join travado (pendência da 3a)
- Hipótese "API falhou e o servidor mandou criptografia a cliente offline": **refutada**. Nos logs dos travados (`CtrlTst06`, `PxTst08`, `SqTst01`) não há `checkPremium error` e o servidor enviou o handshake FML completo, o que só acontece no caminho offline. Causa continua desconhecida (suspeita: cliente de teste).
- Agora há log do tempo da consulta (`debug=true`) e aviso em falha.

### Testes (run-server-test, `debug=true`)
Premium **simulado**: servidor e cliente com `-Dminecraft.api.{auth,account,session,services}.host=http://127.0.0.1:8765` (servidor de sessão falso) e cliente com `hmc.offline.uuid=<UUID Mojang>`; sonda de protocolo para o hello com UUID arbitrário. O HeadlessMC sem essa chave manda um UUID v4 fixo (`22689332-...`).
- Pirata `nottreve_` com o nick marcado `TRUE`: UUID `fcf3576e-...`, pede `/register`.
- Original (simulada) depois do registro da pirata: `continues with online authentication`, UUID `e4ebbbd0-...`, `You are using an online account`, inventário vazio (a pirata tinha 7 diamantes e continuou com eles). Banco intacto.
- Pirata do mesmo IP depois da original: pede `/login` (não herda sessão).
- API fora: pirata entra offline em milissegundos; nick nunca visto com UUID v4 vai para a autenticação online (recusa, sem travar).
- `prevent=true`: pirata com nick premium recebe criptografia (recusada); nick sem conta entra offline.
- Duas com o mesmo nick ao mesmo tempo: antes do `b07f1c4` ficavam as duas online (mesmo IP). Agora ver "Nunca duas com o mesmo nick" abaixo.
- Não testado: conta Mojang real, Fabric/NeoForge (sem JDK 25), respawn após morte da premium.

### Roteiro de teste manual (conta real `nottreve_`)
Servidor `..\EasyAuth Reforged\servidor-teste` (já com o jar novo e o GriefLogger), cliente em `127.0.0.1`.
1. Apague o estado antigo do nick: no console, `auth remove nottreve_` (opcional, só para ver o `/register` de novo).
2. Ordem A: entre com a pirata `nottreve_` → pede `/register`; pegue um item; saia. Entre com a conta original → entra direto, sem senha, sem o item. No console `data get entity nottreve_ UUID` / log `UUID of player nottreve_ is e4ebbbd0-...`.
3. Ordem B: saia das duas, entre de novo com a original e depois com a pirata → a pirata pede `/login` e tem o item dela.
4. Esperado em qualquer ordem: nunca `Invalid session` para a pirata, nunca pedido de senha para a original.

### Resultado dos joins em série (cliente novo a cada join, LuckPerms instalado)
- `online-mode=true`: pirata `nottreve_` com API fora entrou (pede `/login`); 16 de 20 nicks novos entraram, **4 travaram** com a consulta à API respondendo em 170–570 ms; LuckPerms sem `Invalid player data`, `/register` ok.
- Controle `online-mode=false` (login 100% vanilla/Forge, o mod não toca): 13 de 15, **2 travaram**. Conclusão: a travada **não vem do login do mod**; thread dump mostra o cliente ocioso na tela `Connecting`. Suspeita: cliente de teste/Forge (não provada; observar no cliente real).
- Ambiente restaurado: `online-mode=true`, `debug=false`, `mods` só com o EasyAuth novo; backup em `run-server-test/backup-fase3b/` (inclui o banco de antes desta fase). O banco atual tem `nottreve_` com a senha de teste `Teste12345` e jogadores `J3b*`/`C3b*`.

## Fase 3b, requisitos extras (2026-12-09)

### Nunca duas com o mesmo nick (`b07f1c4`)
- Com identidades separadas e `online-mode=true`: se há jogador online com o mesmo nome (sem diferenciar maiúsculas) e **outro UUID**, a conexão nova é recusada com `Player %s is already online!` (mensagem do upstream, já traduzida) em `checkCanPlayerJoinServer`. Quem está dentro não é derrubado. Mesmo UUID segue o upstream (outro IP recusado; mesmo IP substitui a sessão).
- Testado com 2 clientes nas duas ordens (`refused: another identity with this name is online`, `list uuids` mostra só quem estava) e reconexão com o mesmo UUID (`logged in from another location`).
- **Resolvido (decisão do usuário, 2026-12-09):** ver "Dono derruba quem não fez login" no fim.

### Custom packets guardados até o login
- Opção `buffer-custom-packets-until-login` (padrão `true`). `ConnectionMixin` guarda o `ServerboundCustomPayloadPacket` bloqueado (`utils/PacketBuffer`, 64 pacotes / 64 KB) e entrega na server thread quando o jogador autentica; `/logout` e saída descartam. `allow-custom-packets` e `allowed-custom-packets` passam na hora, como antes.
- Testado com Simple Voice Chat 2.6.14: `Holding custom packet voicechat:request_secret` → `/login` → `Delivering held custom packet` → `successfully connected to voice chat`, sem reconectar. Sair sem logar: 3 guardados, 0 entregues.
- Não testado: limite estourado, respawn com fila cheia, `/logout` seguido de `/login` com mod que não reenvia (o pacote já foi entregue uma vez).

## Dono derruba quem não fez login (2026-12-09)
- Só a conexão verificada pela Mojang (`ConnectionAuth.easyAuth$isMojangVerified`, não a dedução por UUID) derruba, e só a sessão de mesmo nome, outro UUID e `isAuthenticated() == false`. Pirata chegando nunca derruba; quem já logou segue protegido (recusa `already online`, como no `b07f1c4`). Mensagem `text.easyauth.accountOwnerJoined` (en_us e pt_br traduzidos; nos outros idiomas está em inglês).
- `@WrapOperation` no `canPlayerLogin` de `handleAcceptedLogin` (**só Forge**; Fabric/NeoForge continuam recusando o dono). O kick só acontece depois de ban, whitelist e demais checagens deixarem o dono passar.
- **Receita 1.20.1:** `ServerGamePacketListenerImpl.disconnect` só fecha o canal depois, então o jogador ainda está na lista quando o novo é colocado. Para remover na hora: `connection.send(ClientboundDisconnectPacket)`, `connection.disconnect(motivo)`, `connection.handleDisconnection()`. Usar o `disconnect` do listener antes disso cria corrida (log mostra `Disconnected` no lugar do motivo).
- O limite de sessões simultâneas por IP não conta a sessão que vai ser derrubada (não testado).
- Testado (`run-server-test`, premium simulado, 2 clientes HeadlessMC): pirata sem `/login` + dono → pirata vê a mensagem, 0 pacotes guardados entregues, dono entra; pirata registrada + dono → dono recusado, pirata fica; dono por cima da própria sessão → `You logged in from another location`; sair e voltar normal. Pirata chegando com o dono online → recusada.
- `WARN handleDisconnection() called twice` aparece uma vez por kick; é inofensivo (o mesmo já sai nas recusas de login).
- Em aberto: servidor lotado recusa o dono antes do kick; conta Mojang real e mensagem em pt-BR não vistas em jogo.
- Teste: no Git Bash, `-Chat "/register ..."` precisa de `MSYS2_ARG_CONV_EXCL='*'` (senão vira caminho); sair de um servidor no cliente de teste é `disconnect`, não `menu`.

## Teste manual do usuário APROVADO (2026-12-09)
Jar com `3f8d4ce` no Atlas LITE (`servidor-teste`, 300+ mods, `online-mode=true`, conexão em `127.0.0.1`), conta original real `nottreve_` e pirata com o mesmo nick. Os quatro casos passaram:
1. original entra direto, sem senha;
2. pirata com o mesmo nick pede /register e é outro personagem;
3. pirata parado na tela de login é derrubado quando a original entra;
4. pirata já logado: a original é recusada.

Ainda em aberto, sem bloquear a beta: a causa do join que travava às vezes (o pirata comum já não consulta a API da Mojang), Fabric/NeoForge sem compilar com JDK 25.

## Fase de otimização e melhorias (plano, 2026-12-11)
Base: `forge-1.20.1` em `4386395` (PR #1 do Claude Duet + `%d`→`%s`, tudo testado no jogo). Release só depois desta fase.
Regras: medir antes e depois; um commit por item; manter o Stonecutter (ports 1.19.2/1.18.2); anotar aqui cada ponto que se afasta do upstream.

1. **Linha de base:** spark no `run-server-test` + 30–50 bots mineflayer (join, `/register`, `/login`, `/login` errado em série, saída). Medir MSPT, tempo de join e heap. Os bots dos testes do PR viram script de regressão (R, C, B, D, Y, G).
2. **Tirar trabalho dos threads críticos:** consulta HTTP à Mojang no thread do Netty, até 10 s por conexão (S12); hash no thread do servidor em `setGlobalPassword` e no register com senha global (S13); `mojang-cache.json` regravado inteiro no Netty a cada nome novo (S1); gravações do `PlayerEntryV1.update()` sem ordem (S5), usar uma fila por banco.
3. **Crescimento sem limite:** conta criada no banco já no hello (A2); `PlayersCache` nunca remove; `MojangUuidCache` e `IpLimitManager` sem expiração.
4. **Robustez:** `getUserData` engole o erro do banco e devolve "não registrado" (S8); validar o config ao carregar (dimensão do spawn, `kickTimeout`, intervalo, `maxPasswordLength` ≤ 71); `ResourceLocation.tryParse`; `load` duplicado com `hidePlayerCoords` (H); código morto do op/deop (S17); higiene (S18, S19).
5. **Pequenos:** `issueTrackerURL` do `mods.toml` apontando para o fork; mensagem de senha longa falando em bytes (S21).
6. **Testes:** source set JUnit só no alvo `1.20.1-forge` (`isAllowedCommand`, `isTooLongToHash`, `encodeName`, permissão de fonte sem jogador).

Decisões do usuário (2026-12-11): padrão do `sessionTimeout` passa de 24 h para **6 h** (21600; só vale para config nova, quem já tem main.conf mantém o valor). A2 (decidido): a conta continua nascendo no hello (guarda status premium, admin pode marcar antes do registro). Em vez disso, limpeza das contas **sem senha** e sem marcação de admin (forcedUuid, online/offline marcado) que não aparecem há **30 dias de servidor ligado**, medidos pelo `gameTime` do mundo (51.840.000 ticks). Opção no config em dias, 0 desliga. Valor anotado maior que o atual (mundo resetado) = conta vista agora; contas antigas sem valor recebem o atual na 1ª limpeza.

## Passagem de sessão (2026-12-11): fase de otimização, parte 1

### Ambiente de medição (tudo em `run-server-test/`, fora do git)
- Jar de referência (build do `a13bd5d`): `backup-otimizacao/easyauth-REF-a13bd5d.jar` (+ `.sha256`). Jars de cada passo em `backup-otimizacao/jars/` (`1-S12`, `2-S13`, `3-cache`).
- Backups de antes da fase: `backup-otimizacao/` (server.properties, ops/usercache/whitelist, `config-EasyAuth/`, `EasyAuth/easyauth.db` + `mojang-cache.json`, `world/`, `mods/` com o jar antigo). Restaurados no fim desta sessão; o spark saiu de `mods` (cópia em `..\EasyAuth Reforged\servidor-teste\mods\spark-1.10.53-forge.jar`).
- Para medir de novo: copiar o spark para `mods`, `max-players=80` e `enable-command-block=true` no server.properties.
- Scripts (bash, rodar de `run-server-test`):
  - `srv.sh up <rotulo>` restaura banco+mundo do backup e sobe; `srv.sh down` para pelo RCON; `srv.sh heap <r>` faz GC e mostra o heap.
  - `run-bench.sh <r> 40` roda a bancada completa (`bots/bench.js`).
  - `regress.sh <r>` roda a regressão completa (R C B D Y, decisão premium/offline S12 com sessão falsa, e G no modo não separado). `cmpreg.sh <r>` compara com `bots/regress-ref.txt`.
  - `s12load.sh`, `s13.sh` e `cachemem.sh` são os cenários de cada item.
- Bots (`bots/`):
  - `join-par.js` (join em vários processos);
  - `flood.js` (hellos crus, uuid offline/v4/none);
  - `observer.js` (bot op logado mede o `/list` a cada 200 ms);
  - `gp.js` (senha global errada; `GP_LOGIN=1` faz /login errado);
  - `stopwith.js`, `rejoin.js`, `s12func.js`, `dbg.js`, `rcon.js`.
- Resultados: `bots/bench-resultados.txt` (todas as medidas), `bots/regress-*.txt`, perfis do spark em `config/spark/*.sparkprofile`.

### Linha de base (jar de referência)
- **Bancada com 40 bots, 3 rodadas:**
  - `/register` em massa: 9–39 ms;
  - `/login` certo ou errado em série: ~250 ms cada (BCrypt fora do thread desde o Z);
  - `/login` em massa (20): ~650 ms;
  - saída de 40: ~240 ms;
  - heap depois do GC: 282→358 MB.
- **O MSPT do spark não serve aqui:** no 1.20.1 os comandos e pacotes rodam entre ticks, fora da medida de tick. O que vale é o observador (`/list` de quem já está em jogo).
- **Join em massa:** o cliente mineflayer é o gargalo (5–16 s com 40). Perfil com todos os threads: o EasyAuth gasta 8 ms no thread do servidor e ~20 ms por hello no Netty (INSERT do SQLite da conta criada no hello).
- **Flood de 2000 hellos com nomes novos:**
  - +2000 linhas no banco e +2000 `PlayerEntryV1` presos (+3,4 MB);
  - o `/list` do observador vai a 167 ms de mediana (máx. 1,3 s), mas o controle com nomes já existentes dá o mesmo: o custo é o handshake do Forge (`ServerLoginPacketListenerImpl.tick`, 31% do thread), não o mod (28 ms).
- **S12 (API da Mojang sem resposta, `url=https://10.255.255.1/`):** 48 hellos v4 fazem joins offline levarem 9 s (controle 0,6–1,4 s) e o observador ficar mais de 10 s sem resposta.
- **S13 (senha global de uso único):** 20 bots × 2 `/register <global errada>` congelam o servidor 9–17 s; `/list` do observador até 4,5–8,9 s.

### Feito (um commit por item, regressão completa igual à referência em todos)
- `1ef9935` **S12**: consulta à Mojang fora do Netty no modo separado (pool de 16 threads, `handleHello` do vanilla roda de novo com a resposta).
  - Mesmo cenário: joins offline 0,6 s, observador no máx. 441 ms, hellos v4 respondidos como antes.
  - **Afasta do upstream** (que ainda consulta no Netty). O modo não separado continua igual ao upstream.
  - O S1 (`mojang-cache.json` gravado no Netty) saiu junto, porque só grava dentro da consulta.
- `8f07b61` **S13**: senha global do `/register` conferida no pool, resultado aplicado no thread do servidor (como o `/login` do Z).
  - Mesmo cenário: 1,4–5 s no total, `/list` no máx. 0,7–2,3 s.
  - Funcional igual: certa registra, errada avisa, 3 erros expulsam.
  - `setGlobalPassword` ficou síncrono de propósito: é comando de op (~300 ms uma vez) e, assíncrono, o RCON perdia a confirmação.
  - **Afasta do upstream.**
- `5fbb144` **item 3 / PlayersCache**: a entrada sai quando o jogador sai e quando a conexão cai no login, só se ainda for o mesmo objeto (`Map.remove(k, v)`).
  - `cachemem.sh`: referência fica com 2040 objetos, novo com 0.
  - `rejoin.js` (mesmo nome com a sessão antiga dentro) igual à referência.
  - **Afasta do upstream.**
  - Por que não varredura por tempo: no 1.20.2+ uma entrada ausente na fase de configuração conta como **autenticado**, e um `getOrCreate` vazio deixaria registrar senha por cima.

### Próximo passo exato
1. Item 3, resto:
   - `MojangUuidCache` sem expiração: o arquivo inteiro é regravado a cada nome novo; proposta: apagar na gravação as entradas `uuid == null` vencidas.
   - `IpLimitManager.ipCache` sem remoção: varrer as vencidas.
   - Medir antes e depois. Sem prova, vira suspeita.
2. Limpeza de contas sem senha (decidida, ainda não começou):
   - **Opção B:** só `forcedUuid` protege; a marca online/offline é ignorada. Efeito aceito pelo usuário: conta marcada offline pelo admin, com nick premium, que fique 30 dias de servidor ligado sem entrar é apagada, recriada e remarcada online sozinha; o admin precisa marcar de novo.
   - 30 dias = 51.840.000 ticks do `gameTime` do overworld (não `dayTime`). Opção em dias, 0 desliga.
   - Campo novo de "visto em" no JSON (`data`) das 5 bases. Conta sem valor recebe o atual na 1ª limpeza. Valor maior que o atual (mundo resetado) = vista agora.
   - Pular quem está online ou no meio do login. Listar e apagar com `getAllData`/`deleteUserData`.
3. Itens 4, 5 e 6 do plano. No item 4, portar o `d5d5614` do upstream (`DBReadException`, falha fechada). Conferir se `langConfig.error.database` existe no fork e cobrir o `LevelDB`, que o upstream não mudou.
4. Medida final (mesmos cenários) e relatório.

### Suspeitas registradas (sem mudança, sem prova)
- **S5:** `update()` em pool sem ordem e `shutdownNow` + 500 ms no stop. Teste `stopwith.js`: todos os jogadores dentro no stop foram gravados (1/1, 5/5, 2/2). O cliente derruba bots no join, então a amostra ficou pequena. Sem prova de perda com SQLite local; MySQL remoto não testado.
- **Hashes em paralelo:** 20 BCrypt ao mesmo tempo (`/login` ou `/register` em massa) ainda seguram o `/list` até 2–3,6 s por disputa de CPU. Possível pool limitado só para hash; não medido.
- **Modo não separado:** a consulta à Mojang continua no Netty, como no upstream.
- **`/register` com senha global sendo op:** pareceu não responder, mas era a armadilha do Git Bash abaixo. Sem bug.

### Armadilhas do ambiente
- **Git Bash:**
  - `MSYS2_ARG_CONV_EXCL='*'` protege só argumentos. Variável de ambiente com `/register` também vira caminho; monte o comando dentro do JS.
  - Com essa variável ligada, `~/...` passado ao python não é convertido: use `C:/Users/...`.
- `srv-start.ps1` com `| tee`: o java herda o pipe e o `tee` nunca termina. Redirecione para arquivo.
- PowerShell `-File` não recebe array: os `-D` vão num texto separado por `;`.
- Não edite `regress.sh` enquanto ele roda (o bash lê o arquivo aos poucos).
- O anti-spam do vanilla derruba bot que manda `/list` a cada 200 ms: dê op ao observador.
- `spark tps` sai no log, não na resposta do RCON.
- Histograma do `jcmd`: a linha termina com o módulo (`(easyauth@...)`).
- O cenário C (IPv6) não roda: `server-ip=127.0.0.1`. Abrir para todas as interfaces exporia o servidor.
- O G depende da API real da Mojang (`markAsOnline`); o teste agora espera a marca TRUE no banco.
- A API real limita consultas: muitas rodadas de `s12func` no mesmo dia podem dar 429.
- Velocidade do flood varia muito entre horários (72 s a 247 s para 2000): compare sempre referência e novo na mesma sessão.

## Fase de otimização, parte 2 e relatório final (2026-12-11)
Continuação da passagem acima. Todos os commits são locais, no `forge-1.20.1`, sem push. Jars de cada passo ficam em `run-server-test/backup-otimizacao/jars/` (`4-mojang-cleanup`, `5-s8-leave`, `6-dim`, `7-final`).

### O que mudou (um commit por item)
| Commit | Item | O que faz | Prova |
|---|---|---|---|
| `1ef9935` | S12 (parte 1) | consulta à Mojang fora do Netty no modo separado | medida (ver parte 1) |
| `8f07b61` | S13 (parte 1) | senha global do `/register` conferida no pool | medida (ver parte 1) |
| `5fbb144` | item 3 (parte 1) | `PlayersCache` solta a entrada na saída e na queda do login | medida: 2040 → 0 objetos |
| `035d1c6` | item 3 | `mojang-cache.json` gravado fora da trava que o Netty usa para ler | medida, abaixo |
| `385f249` | item 3 | limpeza de contas sem senha (30 dias de servidor ligado) | decisão do usuário; teste de casos, abaixo |
| `ab72473` | item 3 | a saída grava só o "visto em", relendo o banco | falha reproduzida, abaixo |
| `daaf4f9` | item 4, S8 | falha fechada quando o banco não lê (porte do `d5d5614`) | falha reproduzida, abaixo |
| `626ebc3` | item 4 | dimensão malformada do `world-spawn` volta para o overworld | falha reproduzida, abaixo |
| `bb9cc30` | decisão | `sessionTimeout` padrão de 6 h, só para config nova | decisão do usuário |
| `46cf093` | item 6 | JUnit só no alvo `1.20.1-forge` (`src/testForge`), 7 testes | `:1.20.1-forge:test` |
| `1f9b20f` | item 3 | saída de jogador autenticado sem senha grava o tempo no `update()` que já existia | corrida por desenho (duas escritas sem ordem); regressão `final8` igual |
| `468e7be` | item 5 | mensagem de senha longa em bytes (S21); `issueTrackerURL` do fork | falha reproduzida, abaixo |

#### `mojang-cache.json` (item 3)
- **Antes:** `get()` e `put()` usavam a mesma trava, e o `put()` regravava o arquivo inteiro segurando essa trava. Depois do S12, `decideWithoutLookup` roda no Netty e chama `get()`.
- **Medida:** microbenchmark com o mesmo código, um thread gravando sem parar e outro lendo a cada 1 ms.
  - 10 mil nomes: `get()` com p50 de 25 ms e máx. de 187 ms → 0,004 ms e máx. de 0,3 ms.
  - 50 mil nomes: p50 de 96 ms e máx. de 548 ms → 0,004 ms e máx. de 0,2 ms.
  - Custo de gravar o arquivo: 6 ms (1 mil nomes), 15 ms (10 mil), 61 ms (50 mil), 101 ms (100 mil).
- **Depois:** `ConcurrentHashMap` lido sem trava; só a gravação do arquivo é serializada. As decisões não mudam.
- **Sem poda, de propósito:** apagar entradas `uuid==null` vencidas mudaria o fallback com a API fora do ar (cliente v4 com nome sabidamente não premium passaria a exigir autenticação online). O crescimento do arquivo fica como suspeita. Ele é limitado pelo rate limit da Mojang.

#### Limpeza de contas sem senha (item 3, decisão do usuário)
- **Config:** `delete-unregistered-accounts-after-days` em `extended.conf`. Padrão 30; 0 desliga.
- **Quando roda:** 1 min depois da partida e depois a cada hora. A passada roda no pool e lê o `gameTime` do overworld e a lista de online no thread do servidor.
- **Campo novo:** `last_seen_game_time` no JSON das 5 bases, no mesmo caminho do `forced_uuid`.
  - Conta sem valor, ou com valor maior que o atual (mundo resetado), recebe o valor atual.
  - A saída do jogador grava o valor só se a conta não tem senha.
- **O que protege uma conta:** só senha ou `forcedUuid`. A marca online/offline é ignorada (opção B, com o efeito colateral aceito).
- **Corrida com o hello:** carregar a conta (`loadOrRegister`) e apagá-la usam a mesma trava por nome (64 travas). A limpeza relê a conta dentro da trava e pula quem está no `PlayersCache` ou online.
- **LevelDB:** `getAllData` lança exceção, então a passada sai sem fazer nada.
- **Teste (`cleanup-test.sh`, banco de teste + 8 contas):**

| Conta | Resultado |
|---|---|
| vencida | apagada |
| marcada offline, vencida | apagada |
| a 51 M ticks (dentro do prazo) | mantida |
| com senha | mantida |
| com `forcedUuid` | mantida |
| sem valor | recebeu o tempo atual |
| no futuro | recebeu o tempo atual |
| vencida, mas online durante a passada | mantida; ganhou o tempo da saída |
| contas antigas (69) | carimbadas na 1ª passada |

- **Regressão:** `cleanup2` igual à referência.
- **Correção `ab72473`:** a 1ª versão do gancho de saída gravava a entrada inteira da memória.
  - Com `SQLITE_BUSY` no hello (entrada carregada vazia), a conta registrada `ReforgedTst01` ficou com a senha **vazia** depois da saída. Reproduzido com o jar `4-mojang-cleanup`.
  - Agora o pool relê a conta sob a trava e grava só o tempo, e só se ela continua sem senha.

#### S8, banco que não lê (item 4, porte do upstream `d5d5614`)
- **Reprodução (`s8.sh`):** um python segura `BEGIN EXCLUSIVE` no `easyauth.db` por 10 s enquanto um bot entra com o nick de uma conta registrada e manda `/register` depois que o banco é liberado.
  - **Referência `a13bd5d`:** o bot recebe "Use /register", registra e a senha do dono é trocada (`$2a$12$MEtG2…` → outra). É tomada de conta.
  - **Novo:** o bot é desconectado com `databaseError` e a senha do dono fica intacta.
- **Como foi portado:**
  - `DBReadException` nas 4 bases SQL/Mongo.
  - Hello recusa a conexão.
  - `checkCanPlayerJoinServer` recusa com o banco fechado ou com erro de leitura.
  - `runDbTask` nos comandos `/auth`.
  - `/account unregister` avisa o erro.
  - Aviso aos ops se o banco ficar fechado depois do `/reload`.
  - Diferenças do upstream: o `LangConfigV1` do fork é plano. Usei o `databaseError` que já existia e criei `databaseUnavailable` em en_us, en_gb e ru_ru; os outros idiomas caem no en_us (AB).
  - O LevelDB já lança `UnsupportedOperationException` em `getUserData`, então falha fechado sem mudança.
- **Regressão:** `s8` igual à referência.

#### Dimensão do `world-spawn` (item 4)
- **Reprodução (`dim.sh`):** `hide-player-coords=true` e `dimension="Bad Dim"`.
  - **Referência:** `ResourceLocationException` no `placeNewPlayer` e todo jogador sem login é expulso com "invalid player data", ou seja, ninguém entra.
  - **Novo:** erro no log ao carregar o config, troca em memória para `minecraft:overworld`, e o jogador entra.
- Dimensão bem formada mas inexistente já é tratada pelo vanilla (cai no overworld).

#### S21 (item 5)
- **Reprodução (`s21.sh`):** `/register "ç×36" "ç×36"` (72 bytes).
  - **Referência:** "Password can be at most 71 characters long!" para uma senha de 36 caracteres.
  - **Novo:** "Password too long: at most 71 bytes (accented letters and symbols count as 2 or more)." (en_us/en_gb/pt_br).
- Sem aspas, o Brigadier recusa qualquer letra com acento antes do mod.

### Medida antes e depois (referência `a13bd5d` × `7-final`, mesma sessão)
**Bancada de 40 bots (`run-bench.sh`), 2 rodadas de cada, intercaladas.** Hoje o cliente mineflayer só conseguiu entrar com 11 a 15 bots por rodada (os outros: `socketClosed` no join, o mesmo gargalo do cliente da parte 1), então as amostras são pequenas.

| Fase | Referência (fr1 / fr2) | Novo (fn1 / fn2) |
|---|---|---|
| `/register` em massa, mediana | 42 / 537 ms | 15 / 28 ms |
| `/login` certo em série, mediana | 483 / 484 ms | 503 / 232 ms |
| `/login` errado em série, mediana | 505 / 482 ms | 461 / 234 ms |
| `/login` em massa, total | 880 / 837 ms | 976 / 748 ms |
| saída em massa | 196 / 223 ms | 189 / 166 ms |
| heap depois do GC, antes → depois | 285→371 / 285→372 MB | 284→377 / 285→368 MB |

- **Conclusão:** sem perda em nenhuma fase.
  - As diferenças de login ficam dentro do ruído entre rodadas (a referência e o novo variam até 2× de uma rodada para a outra).
  - O `/register` em massa ficou mais rápido nas duas rodadas, mas com amostra pequena. Não conto como ganho.
  - Heap igual.
  - A limpeza rodou durante a bancada do novo (69 contas carimbadas na 1ª passada) sem efeito visível.
- **Os ganhos medidos desta fase são os dos cenários próprios de cada item** (S12, S13, `PlayersCache`, `mojang-cache.json`, na tabela de cima). A bancada geral mostra que nada piorou.
- **Regressão completa:** igual à referência em `cleanup2` (jar com `035d1c6` e `385f249` juntos), em `s8` (`ab72473` e `daaf4f9`), em `final` (`7-final`) e em `final8` (`8-final`, com `1f9b20f`). `626ebc3`, `bb9cc30` e `468e7be` só passaram pela regressão final, mais os testes `dim.sh` e `s21.sh`.
- **MSPT do spark:** fora da tabela, porque no 1.20.1 ele não mede comandos e pacotes (ver parte 1).
- **1ª passada da limpeza com +2000 contas sem `last_seen` (`clflood.sh`, observador `/list` por 100 s cobrindo a passada):**
  - referência: med 2, p95 10, máx. 16 ms;
  - `8-final`: med 2, p95 11, máx. 41 ms;
  - nenhum travamento; a passada levou cerca de 10 s no pool.
  - **Contagem da passada, conferida (não é bug):** o "206" era a linha do log cortada pelo `cut -c1-160` do `clflood.sh` ("recorded the time of 2069" → "…206"). O log completo diz 2069. Contagem direta no banco depois do stop (`clflood2.sh`, `clflood3.sh` e `clflood.sh c` + `/tmp/cf_cnt.py`), nos três cenários — contas inseridas antes do start, inseridas com o servidor ligado, e com o observador conectado:
    - total 2097–2098, sem senha 2069, **carimbadas 2069** (todas as 2000 `Fl####`);
    - **nenhuma apagada**;
    - as 28–29 contas com senha ficaram intactas;
    - passada de cerca de 6 s no pool.
  - **Perda de dados:** os casos "com senha", "com `forcedUuid`" e "online durante a passada" ficaram mantidos no `cleanup-test.sh` (tabela acima).
- **JUnit:** 7/7 testes passam em `:1.20.1-forge:build`.

### O que ficou de fora e por quê
- **`IpLimitManager.ipCache` sem remoção:**
  - Cresce só com `/register` de nomes novos vindos de IPs não isentos.
  - No ambiente de teste não dá para provar: loopback é isento, o `server-ip` é 127.0.0.1 e abrir para outras interfaces está vetado.
  - Fica como suspeita.
- **Poda do `mojang-cache.json`:** muda o fallback com a API fora do ar (ver acima). Fica como suspeita.
- **Validação de `kickTimeout`, intervalo e `maxPasswordLength`:**
  - O intervalo ≤ 0 já é tratado como 1 s (`Math.max`).
  - Senha acima de 71 bytes já é barrada por `isTooLongToHash`, seja qual for o `maxPasswordLength`.
  - `kickTimeout` ≤ 0 expulsa na hora, que é o comportamento configurado, sem erro.
  - Nada a corrigir.
- **`ResourceLocation.tryParse`:** resolvido pela validação da dimensão na carga. As chamadas `new ResourceLocation(...)` ficaram como estão (diff mínimo, Stonecutter).
- **S17 (op/deop):**
  - O `administratorCache.clear()` no `/op`/`/deop` só roda para quem não fez login, que não consegue usar esses comandos: é código morto.
  - O efeito é um op removido continuar "admin" até sair, o que só importa depois de `/logout` (custom packets antes do login).
  - O upstream resolveu com cache de 60 s (`e0ee858`). Sem prova de dano, não entrou. Se entrar no futuro, portar o `e0ee858`.
- **S18 e S19** (texto da revisão: `Downloads/Revisão do EasyAuth Reforged (Forge 1.20.1) (export).md`, tabela perto das linhas 213–240). Viram suspeitas, sem mudança, porque não há falha reproduzida:
  - **S18, higiene:**
    - `LogLogin` sem checagem de nulo (`EasyLogger`);
    - backup do config a cada save, sem limite (`ConfigTemplate`);
    - `FileReader` do `server.properties` nunca fechado (`EasyAuth.onStartServer`). Lido uma vez na partida; o Java abre no Windows com compartilhamento de leitura e escrita, então não trava o arquivo.
    - Correções triviais, para uma próxima fase, se o usuário quiser sem prova.
  - **S19:** campos de `PlayerEntryV1` sem `volatile`, usados por threads diferentes. A revisão dá risco baixo, e a correção mexe em todos os campos. Sem falha observada em nenhuma regressão.
- A revisão confirma **H** como descrito acima (local original `PlayerListMixin.java:286` e `:315`) e avisa que tirar a chamada pode quebrar o restauro da posição. Precisa de teste com mod que reaja ao `LoadFromFile`.
- A revisão confirma **S17** como descrito acima.
- **H (`load` duplicado com `hidePlayerCoords`):** é suspeita, sem reprodução. No 1.20.1 o ramo de `hidePlayerCoords` do `PlayerListMixin` (~linhas 280–312) chama `playerManager.load(player)` de novo só para ler o `RootVehicle`. No Forge esse `load` também refaz o `player.load(tag)` e dispara de novo o `PlayerEvent.LoadFromFile` (ver o comentário no `PlayerDataStorageLegacyMixin`). Teste sugerido: um mod/listener que conte o `LoadFromFile` por join com `hide-player-coords=true`.
- **Não testados:**
  - conexão parada no meio do login durante a passada (coberta só pelo `PlayersCache`, por desenho);
  - o cenário "admin registra jogador online antes de sair" não reproduziu perda de senha nem no jar `4-mojang-cleanup`;
  - Stonecutter: o código novo fora de comentários (`AccountCleanup`, ganchos, mixin, `DBReadException`) só foi compilado para `1.20.1-forge`. A versão ativa é a 26.3 e os outros alvos não compilam com o JDK 25 deste ambiente.
- **Teste JUnit da permissão de fonte sem jogador:** precisa de `CommandSourceStack` e do bootstrap do Minecraft. Ficaram só os testes de Java puro.
- **Ficam como estavam (da parte 1):** S5 (ordem das gravações), hashes em paralelo e consulta à Mojang no Netty no modo não separado.

### Pontos em que o fork se afasta do upstream (com a prova)
1. **S12:** consulta à Mojang fora do Netty no modo separado. Medida: joins offline de 9 s → 0,6 s com a API sem resposta.
2. **S13:** senha global do `/register` no pool. Medida: congelamento de 9–17 s → 1,4–5 s.
3. **`PlayersCache`:** a entrada sai na saída e na queda do login. Medida: 2040 → 0 objetos.
4. **`mojang-cache.json`** (o arquivo só existe no fork) lido sem trava. Medida: p50 de 25–96 ms → 0,004 ms.
5. **Limpeza de contas sem senha:** decisão do usuário. O upstream não tem nada parecido (`git log --grep` por purge/clean/expire não acha). Inclui o campo `last_seen_game_time` e a trava por nome no `loadOrRegister`.
6. **Gancho de saída grava só o "visto em":** falha reproduzida (senha apagada).
7. **S8:** segue o `d5d5614`, com diferenças de lang (plano) e o `/account unregister`. Falha reproduzida (tomada de conta).
8. **Validação da dimensão do `world-spawn`:** falha reproduzida (ninguém entra).
9. **`maxPasswordBytes` (S21):** falha reproduzida (mensagem errada).
10. **`sessionTimeout` padrão de 6 h:** decisão do usuário.
11. **`issueTrackerURL` do fork.**
12. **`MojangApi.encodeName` package-private e JUnit em `src/testForge`:** só testes.

### Scripts novos em `run-server-test/` (fora do git)
- `cleanup-test.sh <r>`: casos da limpeza.
- `s8.sh <r> <jar>`: banco travado + `/register`, e admin registrando jogador online.
- `dim.sh <r> <jar>`: dimensão malformada.
- `s21.sh <r> <jar>`: senha de 72 bytes.
- `fila-final.sh`: bancada final.
- `clflood.sh <r> <jar>`: 1ª passada da limpeza com +2000 contas e observador. Ele corta as linhas do log: leia o número da passada no `srv-clf-*.out`.
- `clflood2.sh` / `clflood3.sh <r> <jar>`: o mesmo, com as contas inseridas antes / depois do start, e contagem direta no banco.
- Bots: `hold.js` (entra e fica parado), `s8bot.js` (comandos com hora marcada; `CEDILHA` vira `"ç×36"`).
- Os rótulos da bancada não podem ter hífen: viram nome de bot (`Warm<rotulo>`), e o hífen é recusado pelo `usernameRegexp`.

### Armadilhas novas
- `python -c "print('ç'*36)"` dentro de `$(...)` no Git Bash travou o python do uv. Gere texto não ASCII dentro do JS.
- `python -c` (atalho do uv) chamado dentro de script em segundo plano trava esperando a entrada padrão: use `< /dev/null` ou um heredoc.
- O Brigadier não aceita letras com acento em argumento sem aspas: teste senhas não ASCII entre aspas.
- `srv.sh up ... | tee` trava (já anotado); vale também para scripts novos (`cleanup-test.sh`).
