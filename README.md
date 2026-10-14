# Olympus UI by MyAres — plugin per Arcturus Morningstar 3.5.5

Lato server di [Olympus-UI](https://github.com/myaresdev/Olympus-UI) e [Olympus-renderer](https://github.com/myaresdev/Olympus-renderer). Tutto quello che il client aggiunge a Nitro — menzioni, Battle Pass, hotel view, Builders Tool, classifiche, telefono, Discord… — ha qui la sua parte server, in un unico jar da copiare in `plugins/`. **Il sorgente dell'emulatore non viene toccato**: funziona su un Arcturus 3.5.5 stock.

Server side of [Olympus-UI](https://github.com/myaresdev/Olympus-UI) and [Olympus-renderer](https://github.com/myaresdev/Olympus-renderer). Everything the client adds on top of Nitro — mentions, Battle Pass, hotel view, Builders Tool, leaderboards, phone, Discord… — has its server half here, in a single jar dropped into `plugins/`. **The emulator source is never patched**: it runs on a stock Arcturus 3.5.5.

---

## 🇮🇹

### 1. Migliorie, correzioni e ottimizzazioni

**Bug dell'emulatore corretti senza patchare l'emulatore.** Arcturus non offre un hook sui pacchetti in uscita, quindi il plugin sostituisce l'handler che li invia (`PacketOverrides.replaceHandler`, riflessione sul campo privato `PacketManager.incoming`):
- `RequestInitFriends` (2781) e `SearchUser` (1210) mandavano il look **solo per gli utenti online**, retaggio del vecchio client Flash: gli amici offline comparivano senza avatar. Ora il look viaggia sempre.
- `UserWearBadge` (644) accettava cinque distintivi fissi; ora legge `hotel.badges.max.slots` e si ferma quando il pacchetto finisce.
- `SaveWardrobe` (800) limitava il guardaroba agli slot 0-8; ora qualsiasi slot è valido, un look vuoto cancella lo slot e l'UPDATE aggiorna anche il genere.
- `RenderRoomThumbnail` / `RenderRoomPicture`: Arcturus 3.5.5 inoltra le foto a un camera server esterno che non esiste («camera disabilitata»); il plugin le salva su file e le pubblica nella cartella configurata.
- `DeleteInventoryItems` (10018): il cestino dell'inventario mandava un pacchetto che nessun handler leggeva. Portato da Polaris.
- `RequestRoomSettings` / `RequestRoomBannedUsers`: raggiungibili dal proprietario e da chi ha `acc_anyroomowner`.
- `HabboClubExtendConfirm` (352): la conferma di estensione HC esisteva solo nel client.

**WebSocket Nitro integrato.** Sostituisce `NitroWebsockets-3.2.jar`: stessi event loop del GameServer (zero thread in più), handler `@Sharable` dove non c'è stato, whitelist Origin letta una volta sola, niente `LoggingHandler` e `GamePolicyDecoder` per connessione, bootstrap dell'emulatore intatto. TLS automatico se esistono `ssl/cert.pem` e `ssl/privkey.pem`. Dettagli tecnici nella sezione in fondo.

**Dati costosi in cache.** La classifica distintivi è uno snapshot ricostruito ogni `olympus.badge_leaderboard.cache_seconds` (default 300) leggendo `users_badges` e caricando gli utenti a blocchi di 500; hot looks, stanze ufficiali e valori rari seguono lo stesso schema. Un hotel con molti utenti non paga una query per ogni apertura della finestra.

**Schema del database idempotente.** `SchemaSupport` crea al boot le tabelle e le colonne `olympus_*` che mancano (menzioni, Battle Pass, stile furni, tile camminabile, blocchi utente, hot looks, look a strati, permessi hand item e housekeeping) e **allarga le colonne `look`** quando sono ancora al `varchar(256)` stock, perché i look a strati ripetono i set type nella figure string. Funziona anche su un database Polaris già popolato: se la tabella esiste viene solo completata.

**Test.** JUnit sulle parti pure: whitelist Origin, mascheramento della chat, stato della coda stanza, batch marketplace, badge info, decorazione infostand, permessi, file foto, comandi disponibili, hot looks, stanze ufficiali, livello profilo.

### 2. Nuove funzionalità

| Area | Header | Cosa fa |
|---|---|---|
| **Amici** | 4910 | `FriendRooms`: per ogni stanza con amici online manda id, nome, proprietario, utenti/max e chi c'è dentro. Alimenta la tab «In stanza» del cassetto amici. Non riusa `RoomManager.getRoomsWithFriendsIn`, che filtra per diritti. |
| **Console** | — | Spunte di lettura (`MarkConsoleRead`) e «sta scrivendo» (`ConsoleTyping`) nella chat privata del telefono. |
| **Menzioni** | 4803… | Sistema menzioni portato da Polaris: `@nome` in chat genera una notifica, elenco con letto/eliminato, preferenze per utente, permesso dedicato per le menzioni di massa. Tabelle e chiavi `mentions.*` create se mancano. |
| **Profilo** | 3265 · 2388 · 9415 | Profilo con stato online, livello e profilo nascosto (stessa coda di Polaris); impostazioni del menu «Io»; privacy con quarto flag. |
| **Blocco utenti** | 485 / 697 / 1886 | Tabella `olympus_user_blocks`: lista, blocca, sblocca, esito; il client mostra l'overlay sull'avatar bloccato. |
| **Preferenze** | 2506 · 818 · 1226 | Preferenze chat, indicatore online e wired whisper salvati su `users_settings` invece che nel browser. |
| **Filtro parole** | 3883 / 3333 · 145 / 68 / 1996 | Filtro personale: lettura, aggiunta, rimozione; `ChatMasking` maschera le parole nei messaggi in arrivo. |
| **Sessione** | 4000 | `DisconnectReasons`: il client riceve il motivo (ban, kick, doppia sessione…) prima della chiusura. |
| **Chat** | 4090 · 4091 | `ChatAttachments`: **GIF** (URL con whitelist `static*.klipy.com`) e **messaggi vocali** (salvati su file, limite di durata e dimensione) inviati come messaggi di stanza con bolla dedicata. |
| **Marketplace** | `MarketplaceBatch` | Ritira tutte le offerte, ritira solo le scadute, vendita multipla in un pacchetto. |
| **Stanza** | 7020 / 7021 · 2312 / 3093 / 2208 · 1229 / 438 · 347 | Rimuovi sfondo / rimuovi pittura (`RoomPaintReset`), **coda stanza** con stato e cambio coda (`RoomQueue`), **stanze ufficiali** nel navigatore, `WiredEnvironment`. |
| **Builders Tool** | 4830-4833 | `FurniStyleManager`: opacità, scala, offset e tinta per item in `olympus_furni_style`, caricati per stanza e ritrasmessi a chi entra; ambito «tutta la stanza» con maschera. `WalkTileManager`: altezza di cammino su una casella tramite un item nascosto `olympus_walk_tile` (interazione `tile_walkmagic` nativa), distrutto quando il furno viene raccolto. `BuildersToolMove` per posizione e rotazione. Richiede diritti sulla stanza o `acc_anyroomowner`. |
| **Wired Tools** | `Wired*` | Impostazioni wired della stanza, monitor runtime, variabili utente, inspect e move dell'utente. Accesso solo al rank `olympus.wired.rank_name` (default `Founder`). |
| **Catalogo / HC** | 352 · 9360 | Conferma estensione HC; **Hot looks** (`olympus_hot_looks`) per la tab del catalogo abbigliamento. |
| **Distintivi** | 2895 / 3228 · **9370** | `BadgeInfo`: proprietari e rarità di un badge. **Classifica distintivi**: otto classifiche costruite da `users_badges`, rarità `common / rare / epic / legendary / mythical / unique` dal numero di possessori (soglie `olympus.badge_leaderboard.rarity.*_max_owners`), fino a `entries_per_board` voci, rank del richiedente anche se fuori classifica. Ha sostituito l'API HTTP che prima stava nel CMS. |
| **Hotel view** | 9409-9414 | Landing modificabile dal client: scena, cinque slot, Hall of Fame, voti con reset, salvataggio (solo rank Founder). **Obiettivo di comunità**: metrica (rispetti, login, ecc.), target, scadenza, premio; il progresso è calcolato dal server e aggiornato periodicamente. Seed automatico su tabelle Polaris vuote. |
| **Identità** | 7011 · 7015-7019 | **Nick icon**: catalogo, acquisto con valuta, attivazione, ordine di visualizzazione, prefissi; ritrasmesse nella `RoomUnitCustomization`. |
| **Infostand** | 1031 | Decorazione personalizzata (sfondo, pedana, overlay, card, bordo) salvata per utente e ritrasmessa agli altri insieme alla nick icon. |
| **Battle Pass** | `BattlePassManager` | Stagioni, tier, progresso per utente, riscatto premi (badge, furni, valuta); migrazione propria. Sostituisce la finestra «Guadagni». |
| **Camera** | 1982… | Foto e miniature delle stanze salvate su file (`RoomPictureFile`, `RoomThumbnailFile`) e servite dall'asset server. |
| **Discord** | 10300… | Collegamento account via OAuth2: il plugin scambia il `code` con Discord, salva l'id e risponde con lo stato; scollegamento. Nessun CMS coinvolto. |
| **Comandi** | `AvailableCommandsComposer` | Elenco dei comandi che l'utente può usare, per il popover della chat bar. |
| **Valori rari** | `RareValuesCatalog` | Catalogo dei valori rari per il client. |
| **Permessi** | `UserPermissionsExtension` | Permessi hand item e housekeeping per rank, con migrazioni dedicate; necessari perché Arcturus 3.5.5 non manda la mappa permessi al client. |

### 3. Come funziona e modifiche minori

- **Avvio.** I plugin vengono abilitati prima che esista il `GameServer`, quindi la registrazione dei pacchetti avviene su `EmulatorLoadedEvent` (con `install()` unico anche per l'hot reload da `onEnable`). Gli handler stock vengono sostituiti nella mappa `incoming` di `PacketManager`; quelli nuovi aggiunti con lo stesso meccanismo.
- **Header condivisi.** Gli header dei pacchetti custom sono gli stessi dichiarati nel renderer (`OlympusMessages`): cambiarne uno significa cambiarlo in entrambi.
- **Configurazione** in `emulator_settings`, prefisso `olympus.*` (`olympus.badge_leaderboard.cache_seconds`, `olympus.badge_leaderboard.entries_per_board`, `olympus.badge_leaderboard.rarity.*_max_owners`, `olympus.wired.rank_name`, chiavi Discord…) più `ws.nitro.host / port / ip.header` e `websockets.whitelist` per il WebSocket. Ricaricate su `EmulatorConfigUpdatedEvent`.
- **Build.** `stack\plugin-build.ps1` compila con Maven contro `arcturus/target/Habbo-3.5.5-jar-with-dependencies.jar` (Java 8 target), esegue i test e copia il jar in `arcturus/plugins/`. Su un Arcturus stock basta copiare `Olympus-UI-by-MyAres-*.jar` in `plugins/`.
- **Mai sovrascrivere il jar con l'emulatore acceso.** La JVM carica le classi in modo pigro: un jar sostituito a caldo produce `ZipException` / `NoClassDefFoundError` nei primi handler non ancora toccati. Lo script di build parcheggia il jar in `stack/builds/` se trova l'emulatore in esecuzione e lo installa al riavvio.
- **Minori.** `plugin.json` con `name` «Olympus UI» (senza autore, perché `:plugins` stampa `name + " By " + author`); commenti e banner Octane → Olympus-UI; `DisconnectReasons` centralizzato.

---

## 🇬🇧

### 1. Improvements, fixes and optimisations

**Emulator bugs fixed without patching the emulator.** Arcturus has no hook on outgoing packets, so the plugin swaps the handler that sends them (`PacketOverrides.replaceHandler`, reflection on the private `PacketManager.incoming` field):
- `RequestInitFriends` (2781) and `SearchUser` (1210) sent the look **only for online users**, a leftover from the Flash client: offline friends showed up without an avatar. The look is now always sent.
- `UserWearBadge` (644) accepted a fixed five badges; it now reads `hotel.badges.max.slots` and stops when the packet ends.
- `SaveWardrobe` (800) capped the wardrobe at slots 0-8; any slot is now valid, an empty look deletes the slot and the UPDATE also refreshes the gender.
- `RenderRoomThumbnail` / `RenderRoomPicture`: Arcturus 3.5.5 forwards pictures to a non-existent external camera server ("camera disabled"); the plugin saves them to file and publishes them in the configured folder.
- `DeleteInventoryItems` (10018): the inventory bin sent a packet no handler read. Ported from Polaris.
- `RequestRoomSettings` / `RequestRoomBannedUsers`: reachable by the owner and by anyone with `acc_anyroomowner`.
- `HabboClubExtendConfirm` (352): the HC extension confirm only existed in the client.

**Built-in Nitro WebSocket.** Replaces `NitroWebsockets-3.2.jar`: shares the GameServer event loops (zero extra threads), `@Sharable` handlers wherever stateless, Origin whitelist parsed once, no per-connection `LoggingHandler` and `GamePolicyDecoder`, emulator bootstrap untouched. TLS kicks in automatically when `ssl/cert.pem` and `ssl/privkey.pem` exist. Technical details in the last section.

**Expensive data cached.** The badge leaderboard is a snapshot rebuilt every `olympus.badge_leaderboard.cache_seconds` (default 300) from `users_badges`, loading users in chunks of 500; hot looks, official rooms and rare values follow the same scheme. A busy hotel does not pay a query every time the window opens.

**Idempotent database schema.** `SchemaSupport` creates at boot the `olympus_*` tables and columns that are missing (mentions, Battle Pass, furni style, walk tile, user blocks, hot looks, layered looks, hand item and housekeeping permissions) and **widens the `look` columns** when they are still at the stock `varchar(256)`, because layered looks repeat set types inside the figure string. It also works on an already populated Polaris database: existing tables are only completed.

**Tests.** JUnit on the pure parts: Origin whitelist, chat masking, room queue state, marketplace batch, badge info, infostand decoration, permissions, picture files, available commands, hot looks, official rooms, profile level.

### 2. New features

| Area | Header | What it does |
|---|---|---|
| **Friends** | 4910 | `FriendRooms`: for every room with online friends sends id, name, owner, users/max and who is inside. Feeds the "In room" tab of the friends drawer. Does not reuse `RoomManager.getRoomsWithFriendsIn`, which filters by rights. |
| **Console** | — | Read receipts (`MarkConsoleRead`) and typing indicator (`ConsoleTyping`) in the phone's private chat. |
| **Mentions** | 4803… | Mentions system ported from Polaris: `@name` in chat creates a notification, list with read/deleted, per-user preferences, dedicated permission for mass mentions. Tables and `mentions.*` keys created when missing. |
| **Profile** | 3265 · 2388 · 9415 | Profile with online state, level and hidden profile (same queue as Polaris); "Me" menu settings; privacy with a fourth flag. |
| **User blocking** | 485 / 697 / 1886 | `olympus_user_blocks` table: list, block, unblock, result; the client overlays the blocked avatar. |
| **Preferences** | 2506 · 818 · 1226 | Chat preferences, online indicator and wired whisper stored in `users_settings` instead of the browser. |
| **Word filter** | 3883 / 3333 · 145 / 68 / 1996 | Personal filter: read, add, remove; `ChatMasking` masks the words in incoming messages. |
| **Session** | 4000 | `DisconnectReasons`: the client receives the reason (ban, kick, double session…) before the connection closes. |
| **Chat** | 4090 · 4091 | `ChatAttachments`: **GIFs** (URL whitelisted to `static*.klipy.com`) and **voice messages** (saved to file, duration and size limits) sent as room messages with a dedicated bubble. |
| **Marketplace** | `MarketplaceBatch` | Cancel all offers, cancel only expired ones, multi-item sell in one packet. |
| **Room** | 7020 / 7021 · 2312 / 3093 / 2208 · 1229 / 438 · 347 | Remove background / remove paint (`RoomPaintReset`), **room queue** with status and queue switch (`RoomQueue`), **official rooms** in the navigator, `WiredEnvironment`. |
| **Builders Tool** | 4830-4833 | `FurniStyleManager`: opacity, scale, offset and tint per item in `olympus_furni_style`, loaded per room and rebroadcast to whoever enters; "whole room" scope with a mask. `WalkTileManager`: walking height on a tile through a hidden `olympus_walk_tile` item (native `tile_walkmagic` interaction), destroyed when the furni is picked up. `BuildersToolMove` for position and rotation. Requires room rights or `acc_anyroomowner`. |
| **Wired Tools** | `Wired*` | Room wired settings, runtime monitor, user variables, user inspect and move. Access limited to the `olympus.wired.rank_name` rank (default `Founder`). |
| **Catalog / HC** | 352 · 9360 | HC extension confirm; **Hot looks** (`olympus_hot_looks`) for the clothing catalog tab. |
| **Badges** | 2895 / 3228 · **9370** | `BadgeInfo`: owners and rarity of a badge. **Badge leaderboard**: eight boards built from `users_badges`, rarity `common / rare / epic / legendary / mythical / unique` from the number of owners (`olympus.badge_leaderboard.rarity.*_max_owners` thresholds), up to `entries_per_board` rows, the requester's rank even when off the board. Replaced the HTTP API that used to live in the CMS. |
| **Hotel view** | 9409-9414 | Landing editable from the client: scene, five slots, Hall of Fame, votes with reset, save (Founder rank only). **Community goal**: metric (respects, logins, …), target, deadline, reward; progress computed server-side and refreshed periodically. Auto-seeds empty Polaris tables. |
| **Identity** | 7011 · 7015-7019 | **Nick icons**: catalog, purchase with currency, activation, display order, prefixes; rebroadcast in `RoomUnitCustomization`. |
| **Infostand** | 1031 | Personalised decoration (background, stand, overlay, card, border) stored per user and rebroadcast to others together with the nick icon. |
| **Battle Pass** | `BattlePassManager` | Seasons, tiers, per-user progress, reward claims (badge, furni, currency); own migration. Replaces the "Earnings" window. |
| **Camera** | 1982… | Room pictures and thumbnails saved to file (`RoomPictureFile`, `RoomThumbnailFile`) and served by the asset server. |
| **Discord** | 10300… | OAuth2 account link: the plugin exchanges the `code` with Discord, stores the id and replies with the status; unlink. No CMS involved. |
| **Commands** | `AvailableCommandsComposer` | List of commands the user may run, for the chat bar popover. |
| **Rare values** | `RareValuesCatalog` | Rare values catalog for the client. |
| **Permissions** | `UserPermissionsExtension` | Hand item and housekeeping permissions per rank, with dedicated migrations; needed because Arcturus 3.5.5 does not send the permission map to the client. |

### 3. How it works and minor changes

- **Startup.** Plugins are enabled before the `GameServer` exists, so packet registration happens on `EmulatorLoadedEvent` (with a single `install()` also used by the hot reload from `onEnable`). Stock handlers are swapped in the `PacketManager.incoming` map; new ones are added through the same mechanism.
- **Shared headers.** Custom packet headers are the same ones declared in the renderer (`OlympusMessages`): changing one means changing both.
- **Configuration** in `emulator_settings`, `olympus.*` prefix (`olympus.badge_leaderboard.cache_seconds`, `olympus.badge_leaderboard.entries_per_board`, `olympus.badge_leaderboard.rarity.*_max_owners`, `olympus.wired.rank_name`, Discord keys…) plus `ws.nitro.host / port / ip.header` and `websockets.whitelist` for the WebSocket. Reloaded on `EmulatorConfigUpdatedEvent`.
- **Build.** `stack\plugin-build.ps1` compiles with Maven against `arcturus/target/Habbo-3.5.5-jar-with-dependencies.jar` (Java 8 target), runs the tests and copies the jar to `arcturus/plugins/`. On a stock Arcturus just drop `Olympus-UI-by-MyAres-*.jar` into `plugins/`.
- **Never overwrite the jar while the emulator is running.** The JVM loads classes lazily: a jar replaced on the fly causes `ZipException` / `NoClassDefFoundError` in the first handlers not touched yet. The build script parks the jar in `stack/builds/` when it finds the emulator running and installs it on the next restart.
- **Minor.** `plugin.json` with `name` "Olympus UI" (no author, because `:plugins` prints `name + " By " + author`); Octane → Olympus-UI in comments and banner; centralised `DisconnectReasons`.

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
