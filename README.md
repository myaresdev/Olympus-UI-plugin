# Olympus UI by MyAres — plugin per Arcturus Morningstar 3.5.5

Lato server di [Olympus-UI](https://github.com/myaresdev/Olympus-UI) e [Olympus-renderer](https://github.com/myaresdev/Olympus-renderer). Tutto quello che il client aggiunge a Nitro — menzioni, Battle Pass, hotel view, Builders Tool, classifiche, telefono, Discord… — ha qui la sua metà server, in un unico jar da copiare in `plugins/`. Il sorgente dell'emulatore non si tocca: gira su un Arcturus 3.5.5 stock.

Server side of [Olympus-UI](https://github.com/myaresdev/Olympus-UI) and [Olympus-renderer](https://github.com/myaresdev/Olympus-renderer). Everything the client adds on top of Nitro — mentions, Battle Pass, hotel view, Builders Tool, leaderboards, phone, Discord… — has its server half here, in a single jar dropped into `plugins/`. The emulator source is never patched: it runs on a stock Arcturus 3.5.5.

---

## 🇮🇹

### Bug dell'emulatore sistemati dal plugin

Arcturus non ha un hook sui pacchetti in uscita, quindi per correggere un handler stock lo sostituisco in blocco (`PacketOverrides.replaceHandler`, che va per riflessione sul campo privato `PacketManager.incoming`). Non è elegante ma evita di toccare il sorgente dell'emulatore, e a oggi ho sistemato così:

- `RequestInitFriends` (2781) e `SearchUser` (1210) mandavano il look solo per gli utenti online, retaggio del client Flash, quindi gli amici offline comparivano senza avatar. Ora il look viaggia sempre.
- `UserWearBadge` (644) accettava cinque distintivi fissi; ora legge `hotel.badges.max.slots` e si ferma quando il pacchetto finisce.
- `SaveWardrobe` (800) limitava il guardaroba agli slot 0-8. Qualsiasi slot è valido, un look vuoto cancella lo slot e l'UPDATE aggiorna anche il genere.
- `RenderRoomThumbnail` / `RenderRoomPicture`: Arcturus 3.5.5 inoltra le foto a un camera server esterno che non esiste più e il client dice «camera disabilitata». Il plugin le salva su file e le pubblica nella cartella configurata.
- `DeleteInventoryItems` (10018): il cestino dell'inventario mandava un pacchetto che nessun handler leggeva. L'ho portato da Polaris.
- `RequestRoomSettings` / `RequestRoomBannedUsers` rispondono anche a chi ha `acc_anyroomowner`, non solo al proprietario.
- `HabboClubExtendConfirm` (352): la conferma di estensione HC esisteva solo lato client.

### WebSocket

Il WebSocket per Nitro è dentro il plugin, `NitroWebsockets-3.2.jar` non serve più. Gira sugli stessi event loop del GameServer (zero thread in più), gli handler senza stato sono `@Sharable`, la whitelist Origin viene letta una volta sola, non ci sono più `LoggingHandler` e `GamePolicyDecoder` per connessione e il bootstrap dell'emulatore non viene modificato. TLS parte da solo se trova `ssl/cert.pem` e `ssl/privkey.pem`. La pipeline completa è descritta in fondo a questo file.

### Cache

La classifica distintivi è uno snapshot ricostruito ogni `olympus.badge_leaderboard.cache_seconds` (default 300) leggendo `users_badges` e caricando gli utenti a blocchi di 500. Hot looks, stanze ufficiali e valori rari funzionano allo stesso modo. Aprire la finestra non costa una query.

### Schema

`SchemaSupport` al boot crea le tabelle e le colonne `olympus_*` che mancano (menzioni, Battle Pass, stile furni, tile camminabile, blocchi utente, hot looks, look a strati, permessi hand item e housekeeping) e allarga le colonne `look` se sono ancora al `varchar(256)` stock, perché i look a strati ripetono i set type nella figure string. Su un database Polaris già popolato funziona lo stesso: se la tabella c'è viene solo completata.

### Test

JUnit sulle parti pure: whitelist Origin, mascheramento della chat, stato della coda stanza, batch marketplace, badge info, decorazione infostand, permessi, file foto, comandi disponibili, hot looks, stanze ufficiali, livello profilo.

### Cosa aggiunge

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
| **Chat** | 4090 · 4091 | `ChatAttachments`: GIF (URL con whitelist `static*.klipy.com`) e messaggi vocali (salvati su file, limite di durata e dimensione) inviati come messaggi di stanza con bolla dedicata. |
| **Marketplace** | `MarketplaceBatch` | Ritira tutte le offerte, ritira solo le scadute, vendita multipla in un pacchetto. |
| **Stanza** | 7020 / 7021 · 2312 / 3093 / 2208 · 1229 / 438 · 347 | Rimuovi sfondo / rimuovi pittura (`RoomPaintReset`), coda stanza con stato e cambio coda (`RoomQueue`), stanze ufficiali nel navigatore, `WiredEnvironment`. |
| **Builders Tool** | 4830-4833 | `FurniStyleManager`: opacità, scala, offset e tinta per item in `olympus_furni_style`, caricati per stanza e ritrasmessi a chi entra; ambito «tutta la stanza» con maschera. `WalkTileManager`: altezza di cammino su una casella tramite un item nascosto `olympus_walk_tile` (interazione `tile_walkmagic` nativa), distrutto quando il furno viene raccolto. `BuildersToolMove` per posizione e rotazione. Richiede diritti sulla stanza o `acc_anyroomowner`. |
| **Wired Tools** | `Wired*` | Impostazioni wired della stanza, monitor runtime, variabili utente, inspect e move dell'utente. Solo per il rank `olympus.wired.rank_name` (default `Founder`). |
| **Catalogo / HC** | 352 · 9360 | Conferma estensione HC; hot looks (`olympus_hot_looks`) per la tab del catalogo abbigliamento. |
| **Distintivi** | 2895 / 3228 · **9370** | `BadgeInfo`: proprietari e rarità di un badge. Classifica distintivi: otto classifiche costruite da `users_badges`, rarità `common / rare / epic / legendary / mythical / unique` dal numero di possessori (soglie `olympus.badge_leaderboard.rarity.*_max_owners`), fino a `entries_per_board` voci, rank del richiedente anche se fuori classifica. Ha preso il posto dell'API HTTP che prima stava nel CMS. |
| **Hotel view** | 9409-9414 | Landing modificabile dal client: scena, cinque slot, Hall of Fame, voti con reset, salvataggio (solo rank Founder). Obiettivo di comunità: metrica (rispetti, login, ecc.), target, scadenza, premio; il progresso lo calcola il server e lo aggiorna periodicamente. Seed automatico su tabelle Polaris vuote. |
| **Identità** | 7011 · 7015-7019 | Nick icon: catalogo, acquisto con valuta, attivazione, ordine di visualizzazione, prefissi; ritrasmesse nella `RoomUnitCustomization`. |
| **Infostand** | 1031 | Decorazione personalizzata (sfondo, pedana, overlay, card, bordo) salvata per utente e ritrasmessa agli altri insieme alla nick icon. |
| **Battle Pass** | `BattlePassManager` | Stagioni, tier, progresso per utente, riscatto premi (badge, furni, valuta); migrazione propria. Sostituisce la finestra «Guadagni». |
| **Camera** | 1982… | Foto e miniature delle stanze salvate su file (`RoomPictureFile`, `RoomThumbnailFile`) e servite dall'asset server. |
| **Discord** | 10300… | Collegamento account via OAuth2: il plugin scambia il `code` con Discord, salva l'id e risponde con lo stato; scollegamento. Nessun CMS coinvolto. |
| **Comandi** | `AvailableCommandsComposer` | Elenco dei comandi che l'utente può usare, per il popover della chat bar. |
| **Valori rari** | `RareValuesCatalog` | Catalogo dei valori rari per il client. |
| **Permessi** | `UserPermissionsExtension` | Permessi hand item e housekeeping per rank, con migrazioni dedicate. Servono perché Arcturus 3.5.5 non manda la mappa permessi al client. |

### Come sta insieme

I plugin vengono abilitati prima che esista il `GameServer`, per cui la registrazione dei pacchetti avviene su `EmulatorLoadedEvent`; c'è un unico `install()` che vale anche per l'hot reload da `onEnable`. Gli handler stock vengono sostituiti nella mappa `incoming` di `PacketManager`, quelli nuovi aggiunti con lo stesso meccanismo.

Gli header dei pacchetti custom sono gli stessi dichiarati nel renderer (`OlympusMessages`). Se ne cambi uno lo cambi in tutti e due.

La configurazione sta in `emulator_settings` con prefisso `olympus.*` (`olympus.badge_leaderboard.cache_seconds`, `olympus.badge_leaderboard.entries_per_board`, `olympus.badge_leaderboard.rarity.*_max_owners`, `olympus.wired.rank_name`, chiavi Discord…), più `ws.nitro.host / port / ip.header` e `websockets.whitelist` per il WebSocket. Viene ricaricata su `EmulatorConfigUpdatedEvent`.

Si compila con `stack\plugin-build.ps1`: Maven contro `arcturus/target/Habbo-3.5.5-jar-with-dependencies.jar` (target Java 8), test, copia del jar in `arcturus/plugins/`. Su un Arcturus stock basta copiare `Olympus-UI-by-MyAres-*.jar` in `plugins/`.

Una cosa da non fare: sovrascrivere il jar con l'emulatore acceso. La JVM carica le classi in modo pigro e un jar sostituito a caldo produce `ZipException` / `NoClassDefFoundError` nel primo handler che non era ancora stato toccato. Lo script di build, se trova l'emulatore in esecuzione, parcheggia il jar in `stack/builds/` e lo installa al riavvio.

Minori: `plugin.json` ha `name` «Olympus UI» senza autore, perché `:plugins` stampa `name + " By " + author`; commenti e banner Octane → Olympus-UI; `DisconnectReasons` centralizzato.

---

## 🇬🇧

### Emulator bugs fixed from the plugin

Arcturus has no hook on outgoing packets, so to fix a stock handler I replace it wholesale (`PacketOverrides.replaceHandler`, which goes through reflection on the private `PacketManager.incoming` field). Not pretty, but it keeps the emulator source untouched, and so far this is what I fixed that way:

- `RequestInitFriends` (2781) and `SearchUser` (1210) sent the look only for online users, a leftover from the Flash client, so offline friends showed up without an avatar. The look is always sent now.
- `UserWearBadge` (644) accepted a fixed five badges; it now reads `hotel.badges.max.slots` and stops when the packet runs out.
- `SaveWardrobe` (800) capped the wardrobe at slots 0-8. Any slot is valid, an empty look clears the slot and the UPDATE also updates gender.
- `RenderRoomThumbnail` / `RenderRoomPicture`: Arcturus 3.5.5 forwards photos to an external camera server that no longer exists and the client says "camera disabled". The plugin saves them to disk and publishes them in the configured folder.
- `DeleteInventoryItems` (10018): the inventory bin sent a packet no handler read. Ported from Polaris.
- `RequestRoomSettings` / `RequestRoomBannedUsers` also answer anyone with `acc_anyroomowner`, not just the owner.
- `HabboClubExtendConfirm` (352): the HC extension confirmation only existed client-side.

### WebSocket

The Nitro WebSocket is inside the plugin, `NitroWebsockets-3.2.jar` is no longer needed. It runs on the GameServer's own event loops (zero extra threads), stateless handlers are `@Sharable`, the Origin whitelist is parsed once, there's no `LoggingHandler` or `GamePolicyDecoder` per connection and the emulator bootstrap is left alone. TLS kicks in by itself if `ssl/cert.pem` and `ssl/privkey.pem` exist. The full pipeline is described at the bottom of this file.

### Caching

The badge leaderboard is a snapshot rebuilt every `olympus.badge_leaderboard.cache_seconds` (default 300) by reading `users_badges` and loading users in blocks of 500. Hot looks, official rooms and rare values work the same way. Opening the window doesn't cost a query.

### Schema

`SchemaSupport` creates the missing `olympus_*` tables and columns at boot (mentions, Battle Pass, furni style, walkable tile, user blocks, hot looks, layered looks, hand item and housekeeping permissions) and widens the `look` columns if they're still at the stock `varchar(256)`, because layered looks repeat set types in the figure string. It works on an already populated Polaris database too: if the table is there it just gets completed.

### Tests

JUnit on the pure parts: Origin whitelist, chat masking, room queue state, marketplace batch, badge info, infostand decoration, permissions, photo files, available commands, hot looks, official rooms, profile level.

### What it adds

| Area | Header | What it does |
|---|---|---|
| **Friends** | 4910 | `FriendRooms`: for every room with friends online, sends id, name, owner, users/max and who's inside. Feeds the "In room" tab of the friends drawer. Doesn't reuse `RoomManager.getRoomsWithFriendsIn`, which filters by rights. |
| **Console** | — | Read ticks (`MarkConsoleRead`) and "typing" (`ConsoleTyping`) in the phone's private chat. |
| **Mentions** | 4803… | Mention system ported from Polaris: `@name` in chat creates a notification, list with read/deleted, per-user preferences, dedicated permission for mass mentions. `mentions.*` tables and keys created if missing. |
| **Profile** | 3265 · 2388 · 9415 | Profile with online status, level and hidden profile (same tail as Polaris); "Me" menu settings; privacy with a fourth flag. |
| **User blocks** | 485 / 697 / 1886 | `olympus_user_blocks` table: list, block, unblock, result; the client shows the overlay on the blocked avatar. |
| **Preferences** | 2506 · 818 · 1226 | Chat preferences, online indicator and wired whisper saved to `users_settings` instead of the browser. |
| **Word filter** | 3883 / 3333 · 145 / 68 / 1996 | Personal filter: read, add, remove; `ChatMasking` masks the words in incoming messages. |
| **Session** | 4000 | `DisconnectReasons`: the client gets the reason (ban, kick, double session…) before the socket closes. |
| **Chat** | 4090 · 4091 | `ChatAttachments`: GIFs (URL whitelisted to `static*.klipy.com`) and voice messages (saved to disk, duration and size limits) sent as room messages with their own bubble. |
| **Marketplace** | `MarketplaceBatch` | Withdraw all offers, withdraw only the expired ones, multi-quantity sale in one packet. |
| **Room** | 7020 / 7021 · 2312 / 3093 / 2208 · 1229 / 438 · 347 | Remove background / remove paint (`RoomPaintReset`), room queue with status and queue switching (`RoomQueue`), official rooms in the navigator, `WiredEnvironment`. |
| **Builders Tool** | 4830-4833 | `FurniStyleManager`: opacity, scale, offset and tint per item in `olympus_furni_style`, loaded per room and rebroadcast to whoever enters; "whole room" scope with mask. `WalkTileManager`: walking height on a tile through a hidden `olympus_walk_tile` item (native `tile_walkmagic` interaction), destroyed when the furni is picked up. `BuildersToolMove` for position and rotation. Requires room rights or `acc_anyroomowner`. |
| **Wired Tools** | `Wired*` | Room wired settings, runtime monitor, user variables, user inspect and move. Only for the `olympus.wired.rank_name` rank (default `Founder`). |
| **Catalog / HC** | 352 · 9360 | HC extension confirmation; hot looks (`olympus_hot_looks`) for the clothing catalog tab. |
| **Badges** | 2895 / 3228 · **9370** | `BadgeInfo`: owners and rarity of a badge. Badge leaderboard: eight boards built from `users_badges`, `common / rare / epic / legendary / mythical / unique` rarity from the owner count (`olympus.badge_leaderboard.rarity.*_max_owners` thresholds), up to `entries_per_board` entries, the requester's rank even when off the board. Took the place of the HTTP API that used to live in the CMS. |
| **Hotel view** | 9409-9414 | Landing edited from the client: scene, five slots, Hall of Fame, polls with reset, save (Founder rank only). Community goal: metric (respects, logins, etc.), target, deadline, reward; progress is computed by the server and refreshed periodically. Auto-seed on empty Polaris tables. |
| **Identity** | 7011 · 7015-7019 | Nick icons: catalog, purchase with currency, enable, display order, prefixes; rebroadcast in `RoomUnitCustomization`. |
| **Infostand** | 1031 | Custom decoration (background, platform, overlay, card, border) saved per user and rebroadcast to others together with the nick icon. |
| **Battle Pass** | `BattlePassManager` | Seasons, tiers, per-user progress, reward claim (badges, furni, currency); own migration. Replaces the "Earnings" window. |
| **Camera** | 1982… | Room photos and thumbnails saved to disk (`RoomPictureFile`, `RoomThumbnailFile`) and served by the asset server. |
| **Discord** | 10300… | Account linking via OAuth2: the plugin exchanges the `code` with Discord, stores the id and replies with the status; unlinking. No CMS involved. |
| **Commands** | `AvailableCommandsComposer` | List of the commands the user can run, for the chat bar popover. |
| **Rare values** | `RareValuesCatalog` | Rare values catalog for the client. |
| **Permissions** | `UserPermissionsExtension` | Hand item and housekeeping permissions per rank, with their own migrations. Needed because Arcturus 3.5.5 doesn't send the permission map to the client. |

### How it fits together

Plugins are enabled before the `GameServer` exists, so packet registration happens on `EmulatorLoadedEvent`; there's a single `install()` that also covers hot reload from `onEnable`. Stock handlers are replaced in `PacketManager`'s `incoming` map, new ones are added the same way.

Custom packet headers are the same ones declared in the renderer (`OlympusMessages`). Change one and you change it in both.

Configuration lives in `emulator_settings` under the `olympus.*` prefix (`olympus.badge_leaderboard.cache_seconds`, `olympus.badge_leaderboard.entries_per_board`, `olympus.badge_leaderboard.rarity.*_max_owners`, `olympus.wired.rank_name`, Discord keys…), plus `ws.nitro.host / port / ip.header` and `websockets.whitelist` for the WebSocket. It's reloaded on `EmulatorConfigUpdatedEvent`.

Build with `stack\plugin-build.ps1`: Maven against `arcturus/target/Habbo-3.5.5-jar-with-dependencies.jar` (Java 8 target), tests, jar copied to `arcturus/plugins/`. On a stock Arcturus just drop `Olympus-UI-by-MyAres-*.jar` into `plugins/`.

One thing not to do: overwrite the jar while the emulator is running. The JVM loads classes lazily and a jar swapped on the fly gives `ZipException` / `NoClassDefFoundError` in the first handler that hadn't been touched yet. If the build script finds the emulator running it parks the jar in `stack/builds/` and installs it on the next restart.

Minor: `plugin.json` has `name` "Olympus UI" with no author, because `:plugins` prints `name + " By " + author`; Octane → Olympus-UI in comments and banner; centralised `DisconnectReasons`.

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
