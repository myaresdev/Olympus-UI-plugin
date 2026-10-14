# Olympus UI by MyAres — plugin Arcturus Morningstar 3.5.5

Lato server di [Olympus-UI](https://github.com/myaresdev/Olympus-UI) / [Olympus-renderer](https://github.com/myaresdev/Olympus-renderer): tutte le funzioni che il client aggiunge a Nitro vivono qui, **senza toccare il sorgente dell'emulatore**. Un jar in `plugins/` su un Arcturus 3.5.5 stock.

Server side of [Olympus-UI](https://github.com/myaresdev/Olympus-UI) / [Olympus-renderer](https://github.com/myaresdev/Olympus-renderer): every feature the client adds on top of Nitro lives here, **without patching the emulator source**. One jar in `plugins/` on a stock Arcturus 3.5.5.

---

## 🇮🇹

### 1. Migliorie, fix e ottimizzazioni

- **Handler stock corretti** (sostituiti via `PacketOverrides.replaceHandler`, riflessione su `PacketManager.incoming`): `RequestInitFriends` (2781) e `SearchUser` (1210) mandano il look **anche per gli utenti offline** (bug dell'emulatore, retaggio del vecchio client); `UserWearBadge` (644) accetta `hotel.badges.max.slots` slot invece di 5 fissi; `SaveWardrobe` senza limite di pagine; salvataggio foto/miniatura stanza su file (`RenderRoomThumbnail`/`RenderRoomPicture`); eliminazione oggetti dall'inventario; impostazioni stanza e lista bannati accessibili al proprietario e ai rank abilitati.
- **WebSocket Nitro integrato** (sostituisce `NitroWebsockets-3.2.jar`): stessi event loop del GameServer, zero thread in più, handler `@Sharable`, whitelist Origin pre-parsata, niente `LoggingHandler`/`GamePolicyDecoder` per connessione — dettagli sotto.
- **Snapshot cached** dove i dati sono costosi: classifica distintivi (`olympus.badge_leaderboard.cache_seconds`, default 300, `loadUsers` a chunk di 500), hot looks, stanze ufficiali, valori rari.
- **Migrazioni idempotenti** (`SchemaSupport`): tabelle/colonne `olympus_*` create al boot se mancano (mentions, battle pass, furni style, walk tile, look, permessi hand item e housekeeping); funziona anche su DB Polaris preesistenti.
- **Test JUnit** sulle parti pure (whitelist, mascheramento chat, coda stanza, marketplace batch, badge info, decorazione infostand, permessi, file foto).

### 2. Nuove feature

| Area | Header | Cosa |
|---|---|---|
| Amici | 4910 · console | `FriendRooms` (stanze in cui si trovano gli amici online, tab «In stanza»), spunte di lettura e «sta scrivendo» nella console |
| Menzioni | `MentionManager` | `@nick` in chat → notifica, lista, letto/elimina, preferenze e permesso dedicato |
| Profilo e social | 3265 · 2388 · 9415 · 485/697/1886 | profilo con stato online/livello/profilo nascosto (coda Polaris), tabella `olympus_user_blocks` (blocca/sblocca), preferenze chat, indicatore online, wired whisper, privacy |
| Chat | 2506/818/1226 · 4000 · voce/GIF | filtro parole personale con mascheramento, motivo di disconnessione, **messaggi vocali** e **GIF** salvati dal plugin (`ChatAttachments`) |
| Marketplace | `MarketplaceBatch` | ritira tutte le offerte, ritira le scadute, vendita multipla |
| Stanza | 7020/7021 · 2312/3093/2208 · 1229/438 · 347 | rimuovi sfondo/pittura, **coda stanza**, **stanze ufficiali**, `WiredEnvironment` |
| Catalogo / HC | 352 · 9360 | conferma estensione HC, **Hot looks** (`olympus_hot_looks`) |
| Distintivi | 2895/3228 · **9370** | `BadgeInfo` (proprietari, rarità), **classifica distintivi**: 8 classifiche da `users_badges`, rarità `common/rare/epic/legendary/mythical/unique` con soglie `olympus.badge_leaderboard.rarity.*_max_owners`, rank del viewer |
| Hotel view | 9409-9414 | landing modificabile (scena, 5 slot, Hall of Fame, voti, reset), **obiettivo di comunità** con progresso periodico e tabella premi; seed su tabelle Polaris vuote; edit solo rank Founder |
| Identità | 7011 · 7015-7019 | **nick icon** acquistabili, attivazione, ordine di visualizzazione, prefissi; rebroadcast nella `RoomUnitCustomization` |
| Infostand | 1031 | decorazione personalizzata (sfondo, pedana, overlay, card, bordo) persistita e ritrasmessa agli altri |
| Battle Pass | `BattlePassManager` | stagioni, tier, progresso, riscatto premi (migrazione propria) |
| Builders Tool | `BuildersTool*` | spostamento furni, stile furni/stanza (`FurniStyleManager`), tile camminabili (`WalkTileManager`) |
| Wired Tools | `Wired*` | impostazioni wired della stanza, monitor runtime, variabili utente, inspect/move — accesso per rank (`WiredAccess`) |
| Valori rari | `RareValuesCatalog` | catalogo valori rari per il client |
| Discord | `DiscordLinks` | collegamento account via OAuth2 gestito dal plugin, **senza CMS** |
| Comandi | `AvailableCommandsComposer` | lista comandi disponibili per il popover della chat bar |
| Permessi | `UserPermissionsExtension` | hand item e housekeeping per rank, migrazioni dedicate |

### 3. Funzionamento generale e modifiche minori

- **Registrazione**: `OlympusUiPlugin.onEnable` sostituisce/aggiunge gli handler nella mappa `incoming` di `PacketManager`; gli header custom sono gli stessi dichiarati nel renderer (`OlympusMessages`). Cambiarne uno = cambiarlo in entrambi.
- **Config** in `emulator_settings` con prefisso `olympus.*` (es. `olympus.badge_leaderboard.cache_seconds`, `olympus.badge_leaderboard.entries_per_board`) e chiavi `ws.nitro.*` per il WebSocket; ricaricate su `EmulatorConfigUpdatedEvent`.
- **Build**: `stack\plugin-build.ps1` compila contro `arcturus/target/Habbo-3.5.5-jar-with-dependencies.jar` e copia il jar in `arcturus/plugins/`. **Mai sovrascrivere il jar con l'emulatore acceso**: fermarlo, copiare, riavviare.
- **Minori**: commenti e banner Octane → Olympus-UI; `DisconnectReasons` centralizzato; `LookColumnMigration` allarga le colonne `look` (varchar 256 stock) perché i look a strati ripetono i set type nella stringa figura.

---

## 🇬🇧

### 1. Improvements, fixes and optimisations

- **Fixed stock handlers** (swapped through `PacketOverrides.replaceHandler`, reflection on `PacketManager.incoming`): `RequestInitFriends` (2781) and `SearchUser` (1210) now send the look **for offline users too** (emulator bug inherited from the old client); `UserWearBadge` (644) accepts `hotel.badges.max.slots` slots instead of a fixed 5; `SaveWardrobe` without page limit; room picture/thumbnail saved to file (`RenderRoomThumbnail`/`RenderRoomPicture`); inventory item deletion; room settings and ban list reachable by the owner and enabled ranks.
- **Built-in Nitro WebSocket** (replaces `NitroWebsockets-3.2.jar`): shares the GameServer event loops, zero extra threads, `@Sharable` handlers, pre-parsed Origin whitelist, no per-connection `LoggingHandler`/`GamePolicyDecoder` — details below.
- **Cached snapshots** where data is expensive: badge leaderboard (`olympus.badge_leaderboard.cache_seconds`, default 300, `loadUsers` in chunks of 500), hot looks, official rooms, rare values.
- **Idempotent migrations** (`SchemaSupport`): `olympus_*` tables/columns created at boot when missing (mentions, battle pass, furni style, walk tile, look, hand item and housekeeping permissions); works on pre-existing Polaris databases.
- **JUnit tests** on the pure parts (whitelist, chat masking, room queue, marketplace batch, badge info, infostand decoration, permissions, picture files).

### 2. New features

| Area | Header | What |
|---|---|---|
| Friends | 4910 · console | `FriendRooms` (rooms where online friends are, "In room" tab), console read receipts and typing indicator |
| Mentions | `MentionManager` | `@nick` in chat → notification, list, read/delete, preferences and dedicated permission |
| Profile & social | 3265 · 2388 · 9415 · 485/697/1886 | profile with online state/level/hidden profile (Polaris queue), `olympus_user_blocks` table (block/unblock), chat preferences, online indicator, wired whisper, privacy |
| Chat | 2506/818/1226 · 4000 · voice/GIF | personal word filter with masking, disconnect reason, **voice messages** and **GIFs** stored by the plugin (`ChatAttachments`) |
| Marketplace | `MarketplaceBatch` | cancel all offers, cancel expired, multi-item sell |
| Room | 7020/7021 · 2312/3093/2208 · 1229/438 · 347 | remove background/paint, **room queue**, **official rooms**, `WiredEnvironment` |
| Catalog / HC | 352 · 9360 | HC extension confirm, **Hot looks** (`olympus_hot_looks`) |
| Badges | 2895/3228 · **9370** | `BadgeInfo` (owners, rarity), **badge leaderboard**: 8 boards from `users_badges`, rarity `common/rare/epic/legendary/mythical/unique` with `olympus.badge_leaderboard.rarity.*_max_owners` thresholds, viewer rank |
| Hotel view | 9409-9414 | editable landing (scene, 5 slots, Hall of Fame, votes, reset), **community goal** with periodic progress and rewards table; seeds empty Polaris tables; edit for Founder rank only |
| Identity | 7011 · 7015-7019 | purchasable **nick icons**, activation, display order, prefixes; rebroadcast in `RoomUnitCustomization` |
| Infostand | 1031 | personalised decoration (background, stand, overlay, card, border) persisted and rebroadcast to others |
| Battle Pass | `BattlePassManager` | seasons, tiers, progress, reward claims (own migration) |
| Builders Tool | `BuildersTool*` | furni move, furni/room style (`FurniStyleManager`), walkable tiles (`WalkTileManager`) |
| Wired Tools | `Wired*` | room wired settings, runtime monitor, user variables, inspect/move — rank-gated (`WiredAccess`) |
| Rare values | `RareValuesCatalog` | rare values catalog for the client |
| Discord | `DiscordLinks` | OAuth2 account link handled by the plugin, **no CMS involved** |
| Commands | `AvailableCommandsComposer` | available commands list for the chat bar popover |
| Permissions | `UserPermissionsExtension` | hand item and housekeeping per rank, dedicated migrations |

### 3. How it works and minor changes

- **Registration**: `OlympusUiPlugin.onEnable` replaces/adds handlers in the `PacketManager.incoming` map; custom headers are the same ones declared in the renderer (`OlympusMessages`). Changing one means changing both.
- **Config** in `emulator_settings` under the `olympus.*` prefix (e.g. `olympus.badge_leaderboard.cache_seconds`, `olympus.badge_leaderboard.entries_per_board`) plus `ws.nitro.*` keys for the WebSocket; reloaded on `EmulatorConfigUpdatedEvent`.
- **Build**: `stack\plugin-build.ps1` compiles against `arcturus/target/Habbo-3.5.5-jar-with-dependencies.jar` and copies the jar to `arcturus/plugins/`. **Never overwrite the jar while the emulator is running**: stop, copy, restart.
- **Minor**: Octane → Olympus-UI in comments and banner; centralised `DisconnectReasons`; `LookColumnMigration` widens the `look` columns (stock varchar 256) because layered looks repeat set types inside the figure string.

---

## Websocket Nitro (sostituisce NitroWebsockets-3.2.jar)

Package `com.myares.olympus.websocket`. Endpoint `ws://` (o `wss://` se esistono `ssl/cert.pem` + `ssl/privkey.pem`)
sugli stessi event loop del GameServer (zero thread in piu) ma con un `ServerBootstrap` proprio: il listener TCP 3000
non viene toccato. Chiavi `emulator_settings` identiche al vecchio plugin: `ws.nitro.host`, `ws.nitro.port`,
`ws.nitro.ip.header`, `websockets.whitelist` (`host`, `*.dominio`, `*`), ricaricate su `EmulatorConfigUpdatedEvent`.

Pipeline: [tls] -> HttpServerCodec -> HttpObjectAggregator(16 KB, solo handshake) -> `HandshakeGuardHandler`
(Origin whitelist gia parsata, IP reale dal header proxy, si rimuove dopo l'handshake) -> WebSocketServerProtocolHandler
(frame max = 4 + 417792 B, il limite di `GameByteFrameDecoder`) -> `BinaryFrameDecoder`/`BinaryFrameEncoder` (frame binario <-> ByteBuf con `retain()`, niente copie; frame testo scartati)
-> catena stock di GameServer (`GameByteFrameDecoder`, `GameByteDecoder`, `IdleTimeoutHandler`, `GameMessageRateLimit`,
`GameMessageHandler`, `GameServerMessageEncoder`). Rispetto al vecchio plugin: niente `LoggingHandler` e `GamePolicyDecoder`
per connessione, handler condivisi (`@Sharable`) dove sono senza stato, whitelist non piu ricalcolata a ogni handshake,
bootstrap dell'emulatore non piu modificato. L'allocatore resta heap/unpooled come nello stock: `GameByteDecoder` copia
attraverso buffer intermedi che non rilascia, un pool si svuoterebbe.

Build: `stack\plugin-build.ps1` (compila contro `arcturus/target/Habbo-3.5.5-jar-with-dependencies.jar`
e copia il jar in `arcturus/plugins/`). Su un Arcturus stock basta copiare `Olympus-UI-by-MyAres-*.jar` in `plugins/`.
