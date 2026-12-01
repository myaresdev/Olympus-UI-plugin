<p align="center">
  <a href="https://discord.gg/KfvrjXYbah"><img src="https://img.shields.io/badge/Discord-OION%20Labs-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord: OION Labs" height="56"></a>
  <br>
  <b><a href="https://discord.gg/KfvrjXYbah">discord.gg/KfvrjXYbah</a></b>
  <br>
  support, install guide, announcements · supporto, guida d'installazione, annunci
</p>

# Olympus UI by MyAres — plugin for Arcturus Morningstar 3.5.5

Server side of [Olympus-UI](https://github.com/myaresdev/Olympus-UI) and [Olympus-renderer](https://github.com/myaresdev/Olympus-renderer). Everything the client adds on top of Nitro — mentions, Battle Pass, hotel view, Builders Tool, leaderboards, phone, Discord… — has its server half here, in a single jar dropped into `plugins/`. The emulator source is never patched: it runs on a stock Arcturus 3.5.5.

Lato server di [Olympus-UI](https://github.com/myaresdev/Olympus-UI) e [Olympus-renderer](https://github.com/myaresdev/Olympus-renderer). Tutto quello che il client aggiunge a Nitro — menzioni, Battle Pass, hotel view, Builders Tool, classifiche, telefono, Discord… — ha qui la sua parte server, in un unico jar da copiare in `plugins/`. Il sorgente dell'emulatore non viene modificato: funziona su un Arcturus 3.5.5 stock.

---

## 🇬🇧

### Download

- Prebuilt jar: [Releases](https://github.com/myaresdev/Olympus-UI-plugin/releases/latest) → `Olympus-UI-by-MyAres-<version>.jar`. Cloning and building the source is not required to use the plugin.
- Install: with the emulator stopped, copy the jar into `plugins/` of Arcturus Morningstar 3.5.5 and remove `NitroWebsockets-*.jar` (the plugin opens the WebSocket itself). The `olympus_*` tables and columns are created at the first start.
- Runtime: the emulator must run on Java 16 or later (the plugin calls Java 16 APIs); the stack runs it on JDK 21.
- Each release is built with `mvn package` from the tag it is attached to; the SHA-256 of the jar is in the release notes. Licence GPL-3.0: the source of a release is this repository at that tag.

### Stock handler overrides

Arcturus exposes no hook on outgoing packets. Stock handlers that need fixing are replaced through `PacketOverrides.replaceHandler` (reflection on the private `PacketManager.incoming` field), with no changes to the emulator source.

- `RequestInitFriends` (2781), `SearchUser` (1210): the look was sent only for online users (Flash client leftover); offline friends appeared without an avatar. The look is always included.
- `UserWearBadge` (644): fixed five badges → reads `hotel.badges.max.slots` and stops at end of packet.
- `SaveWardrobe` (800): wardrobe capped at slots 0-8 → any slot valid; empty look = slot cleared; the UPDATE also sets gender.
- `RenderRoomThumbnail` / `RenderRoomPicture`: Arcturus 3.5.5 forwards photos to a defunct external camera server ("camera disabled"). Photos are saved to disk in the configured folder.
- `DeleteInventoryItems` (10018): the inventory bin packet had no handler. Ported from Polaris.
- `RequestRoomSettings` / `RequestRoomBannedUsers`: also accessible with `acc_anyroomowner`.
- `HabboClubExtendConfirm` (352): HC extension confirmation, missing server-side.
- `FloorPlanSaveEvent` (875): the stock handler refused any plan touching a tile under a furni. A height change moves the furni by the same amount, together with whatever stands on it; for a removed tile the last field of the packet decides between the owner's inventory and leaving the furni in place; a plan that got smaller is widened with void tiles up to the furni left in place. A door outside the map or off a tile is refused before any furni is moved.

### WebSocket

Replaces `NitroWebsockets-3.2.jar`.

- Runs on the GameServer event loops, no extra threads.
- `@Sharable` handlers where stateless; Origin whitelist parsed once.
- No per-connection `LoggingHandler` or `GamePolicyDecoder`; emulator bootstrap untouched.
- Automatic TLS when `ssl/cert.pem` and `ssl/privkey.pem` exist.
- Fragmented messages reassembled (`WebSocketFrameAggregator`) before the game decoders: Chromium splits a message above ~128 KiB into continuation frames, so a large room photo never reached its handler.
- Detailed pipeline in the section at the bottom of the file.

### Starter kit (UI HTTP server)

Package `com.myares.olympus.ui`. Everything stays where it belongs: the client (Olympus UI) and the Nitro assets live on the CMS web server, the emulator only exposes the setup API and the two client config files. The UI reads them from here (`client-mode.json` → `emulatorConfigBaseUrl: http://<emulator>:8088/configuration/`) and shows the wizard at the CMS URL until the setup is done.

- `UiHttpServer`: Netty on `olympus.ui.host:olympus.ui.port` (default `0.0.0.0:8088`; **not** 3000, the stock `game.port` TCP listener), same event loops as the websocket, own bootstrap, disk reads on a dedicated 4-thread pool. Starts when `olympus.ui.enabled` (default `1`). TLS from the same `ssl/cert.pem` + `ssl/privkey.pem` as the websocket.
- Routes: `/configuration/renderer-config.json` and `/configuration/ui-config.json` → `SetupStore`, CORS for any origin (the page lives on the CMS); `/api/setup/*`; `/` → plain-text notice. Optional, only when the keys are set: `olympus.ui.dir` → also serves the UI build (SPA fallback), `olympus.ui.assets.dir` → `/nitro-assets/*` (expects `bundled/` and `gamedata/`); `/usercontent/camera/*`, `/usercontent/camera/thumbnail/*`, `/usercontent/voice/*` → the `imager.location.output.*` folders where the plugin stores photos and voice messages; `/configuration/renderer-config.json` and `/configuration/ui-config.json` → `SetupStore`.
- `SetupStore`: both files (plus `setup.json`) live in `olympus.ui.configuration.dir` (default `plugins/olympus-ui/`). Until they exist the UI gets the template shipped in the jar (`src/main/resources/templates/`) with the values discovered by `DiscoveredDefaults` (`RequestOrigin`: `Host` header, or `X-Forwarded-Proto`/`X-Forwarded-Host`/`X-Forwarded-Port` behind a reverse proxy or Cloudflare → `socket.url`, `api.url`, `setup.api.url`; the page's `Origin` header gives the site → `url.prefix`, `asset.url`, `gamedata.url`, … point at the CMS unless `olympus.ui.assets.dir` is set; a public `https` yields a `wss` WebSocket proposal) and `setup.completed: false`: the client shows the setup page instead of the hotel. `olympus.ui.public.url` replaces scheme, host and port when the proxy sends no such headers.
- API: `GET /api/setup/state` (state, discovered values, emulator version, assets present, writable folder; `site` = the website folder user content is stored in, `proxy` = the IP header in use, the proxy headers found on this request and `olympus.ui.public.url`); `POST /api/setup` with `{ "renderer": {…}, "ui": {…}, "assets": { "dir": "…" }, "site": { "dir": "…" }, "proxy": { "ip.header": "…", "public.url": "…" } }` (per-key overrides on the template, atomic write, adds the page host to `websockets.whitelist` and persists it; `assets.dir` is the assets folder on the emulator's machine: `AssetsFolder` checks it and stores `<dir>/c_images/album1584` in `olympus.badges.custom.dir`; `site.dir` is the website's public folder on the emulator's machine: `SiteFolder` creates `usercontent/camera/thumbnail`, `usercontent/voice` and `usercontent/badgeparts/generated` in it and stores `imager.location.output.camera / thumbnail / voice`, `imager.location.badgeparts`, `imager.location.output.badges`, `camera.url` (`<site>/usercontent/camera/`) and `voice.url` (`<emulator>/usercontent/voice/`); `proxy["ip.header"]` → `ws.nitro.ip.header`, empty for a direct connection; `proxy["public.url"]` → `olympus.ui.public.url`. Every answer is checked before anything is stored: a refused one answers 400 with `folder_not_found`, `badge_folder_unusable`, `usercontent_unwritable`, `invalid_ip_header` or `invalid_public_url` and nothing is written); `POST /api/setup/reset`; `GET /api/setup/probe?url=` (server-side HEAD, avoids CORS false negatives); `GET /api/setup/assets-folder?dir=` (same check as the save, `{ dir, ok, error }` with `folder_not_found` or `badge_folder_unusable`); `GET /api/setup/site-folder?dir=` (same, with `folder_not_found` or `usercontent_unwritable`). Writes go through `SetupAuthorization` (loopback included): `X-Olympus-Setup-Token` header carrying a session token obtained from `POST /api/setup/auth` `{ "sso", "password" }` (the account behind `users.auth_ticket = sso` needs `rank >= olympus.ui.setup.min.rank`, default 7, and confirms its own password; bcrypt `$2y$`/`$2a$`/`$2b$` hashes checked with jBCrypt vendored under `com.myares.olympus.vendor.jbcrypt`, ISC licence; 5 failures per IP → 2-minute lock; session lives 30 minutes), **or** the token printed in the log at start-up. `GET /api/setup/state?sso=` returns in `auth` who the account is and whether the rank is enough, so the page asks the right person for the password.
- A fresh setup enables the game center (`game.center.enabled: true` in the `ui-config.json` template): SnowStorm ships with the plugin. When the configuration file cannot be written, `SetupApi.save` puts the previous settings back, so memory and disk never disagree.
- JUnit tests: `StaticFiles` (traversal, MIME, index), `DiscoveredDefaults`, `ConfigTemplates`, `SetupStore`, `SetupAuthorization`.

### VPS

- Ports: `olympus.ui.port` (default `8088`: setup API and the two client config files) and `ws.nitro.port` (default `2096`: game socket), both bound at emulator start-up; the players' browsers must reach both.
- Client: `client-mode.json` → `emulatorConfigBaseUrl` = public address of the emulator + `/configuration/` (`https://hotel.example:8443/configuration/`, or `https://hotel.example/emu/configuration/` behind the proxy below). The wizard calls `/api/setup/*` on the same address.
- Site on `https`: a browser blocks `http://` and `ws://` from an `https` page (mixed content), so both ports need TLS. Either `ssl/cert.pem` + `ssl/privkey.pem` next to the emulator (both listeners switch to `https` / `wss`; the files are read at start-up only: restart after a certificate renewal) or a reverse proxy that terminates TLS.
- Cloudflare with the proxy on forwards only these ports. HTTP: `80`, `8080`, `8880`, `2052`, `2082`, `2086`, `2095`. HTTPS: `443`, `2053`, `2083`, `2087`, `2096`, `8443`. `2096` passes, `8088` does not: set `olympus.ui.port` to a port of the list (`8443`) or route both listeners through nginx on `443`. Player address: `CF-Connecting-IP` (setup, emulator step → `ws.nitro.ip.header`).
- nginx on `443` in front of both listeners:

  ```nginx
  location /emu/ {
      proxy_pass http://127.0.0.1:8088/;
      proxy_set_header Host $host;
      proxy_set_header X-Forwarded-Proto $scheme;
      proxy_set_header X-Forwarded-Host $host;
      proxy_set_header X-Real-IP $remote_addr;
  }

  location /ws {
      proxy_pass http://127.0.0.1:2096;
      proxy_http_version 1.1;
      proxy_set_header Upgrade $http_upgrade;
      proxy_set_header Connection "upgrade";
      proxy_set_header X-Real-IP $remote_addr;
      proxy_read_timeout 3600s;
  }
  ```

  `emulatorConfigBaseUrl` = `https://hotel.example/emu/configuration/`; socket = `wss://hotel.example/ws` (the handshake accepts any path), typed in the emulator step, where the proposal ends in `:2096`; player address: `X-Real-IP`.
- Proxy that forwards no `X-Forwarded-*` header: the emulator sees `127.0.0.1`. The page sends the address the browser reached (stored in `olympus.ui.public.url`) and the socket is proposed on that host instead of `ws://127.0.0.1:2096`.
- Connection test of the wizard: the host of the page enters `websockets.whitelist` when the setup is unlocked (password or token), not only on save. Until then the default whitelist (`localhost`) refuses the handshake from any other host.
- Wrong socket already saved (the client stops at «The client cannot reach the emulator»): delete `renderer-config.json` and `ui-config.json` in `plugins/olympus-ui/` (their presence is checked on every request, no restart) and reload the client, or `POST /api/setup/reset` with `X-Olympus-Setup-Token`. The start-up token is logged only while the setup is pending.

### Caching

- Badge leaderboard: snapshot rebuilt every `olympus.badge_leaderboard.cache_seconds` (default 300) from `users_badges`, users loaded in blocks of 500.
- Hot looks, official rooms and rare values follow the same scheme.

### Database schema

- `SchemaSupport` creates missing `olympus_*` tables and columns at boot: mentions, Battle Pass, furni style, walkable tile, user blocks, hot looks, layered looks, hand item and housekeeping permissions.
- `look` columns widened when still at the stock `varchar(256)` (layered looks repeat set types in the figure string).
- Feature migrations add their own tables and columns: `olympus_room_surface_style`, `olympus_room_ambient`, `olympus_gram_posts / likes / comments / follows`, `olympus_badge_rarity`, name prefixes, Battle Pass tasks and premium flag, `hall_of_fame_count`.
- Idempotent: on an already populated Polaris database existing tables are only completed.

### Tests

JUnit on pure components: Origin whitelist, chat masking, room queue state, marketplace batch, badge info, infostand decoration, permissions, photo files, available commands, hot looks, official rooms, profile level.

### Features

| Area | Header | Description |
|---|---|---|
| **Friends** | 4910 | `FriendRooms`: for every room with friends online sends id, name, owner, users/max and occupants. Feeds the "In room" tab of the friends drawer. Does not use `RoomManager.getRoomsWithFriendsIn`, which filters by rights. |
| **Console** | — | Read ticks (`MarkConsoleRead`) and "typing" (`ConsoleTyping`) in private chat. |
| **Messenger** | 4900-4906 | `OlympusMessenger`: persistent private chat behind the phone messenger, stored in `messenger_messages` (Polaris history schema). Arcturus drops a private message to an offline friend: here the recipient gets it live when online and as unread history at the next login. Send acknowledgement; the sender can hide his own message for everyone within 120 seconds (`deleted_at`); a user clears a conversation on his own side only (`messenger_members.cleared_before_id`). Nothing is deleted from the database. |
| **Gram** | 4850-4865 | `Gram`: the `<hotel>gram` phone app. A post is a camera photo (published from the camera checkout or picked among the photos the player owns as furni) or a short text. Friends and explore feeds, likes, comments, profile with follow, new posts broadcast to the users online. |
| **Mentions** | 4803… | Ported from Polaris: `@name` in chat creates a notification; list with read/deleted, per-user preferences, dedicated permission for mass mentions. `mentions.*` tables and keys created if missing. |
| **Profile** | 3265 · 2388 · 9415 | Online status, level and hidden profile (same tail as Polaris); "Me" menu settings; privacy with a fourth flag. |
| **User blocks** | 485 / 697 / 1886 | `olympus_user_blocks` table: list, block, unblock, result. |
| **Preferences** | 2506 · 818 · 1226 | Chat preferences, online indicator and wired whisper on `users_settings`. |
| **Word filter** | 3883 / 3333 · 145 / 68 / 1996 | Personal filter: read, add, remove; `ChatMasking` masks words in incoming messages. |
| **Session** | 4000 | `DisconnectReasons`: disconnect reason (ban, kick, double session, …) sent before closing. |
| **Chat** | 4090 · 4091 | `ChatAttachments`: GIFs (URL whitelisted to `static*.klipy.com`) and voice messages (saved to disk, duration and size limits) as room messages with a dedicated bubble. |
| **Marketplace** | `MarketplaceBatch` | Withdraw all offers, withdraw expired, multi-quantity sale in one packet. |
| **Room** | 7020 / 7021 · 2312 / 3093 / 2208 · 1229 / 438 · 347 | `RoomPaintReset` (remove background / paint), `RoomQueue` (queue with status and switching), official rooms, `WiredEnvironment`. |
| **Room surfaces** | 4835 / 4836 | `RoomSurfaceStyleManager`: opacity and tint of floor and walls and the colour behind the room, per room, in `olympus_room_surface_style`; sent on room entry, saved and rebroadcast with room rights or `acc_anyroomowner`. A paint reset sends `0.0`, which the renderer draws in its configured default surfaces. |
| **Room ambient** | 4837 / 4838 | `RoomAmbientManager`: colour grading per room (fixed grade or day cycle on hotel time) in `olympus_room_ambient`, set by whoever has rights in the room. |
| **Furni footprint** | `FootprintHook` | Furni occupying tiles that are not a rectangle: the furni declares them (`olympusFootprint`) and every room gets a `FootprintTileCache`. |
| **Habbicons** | 9417 / 9410 | The habbicon picked in the chat bar is relayed to the room and drawn above the avatar; it counts as talking, so a muted player or room shows nothing. |
| **Emulator stats** | 9470 | `EmuStats`: one snapshot per request for the staff window (memory, CPU, threads, players, rooms, connection pool), restricted to `acc_modtool_room_info`. |
| **Builders Tool** | 4830-4833 | `FurniStyleManager`: opacity, scale, offset and tint per item in `olympus_furni_style`, loaded per room and rebroadcast on entry; "whole room" scope with mask. `WalkTileManager`: walking height through a hidden `olympus_walk_tile` item (native `tile_walkmagic` interaction), removed when the furni is picked up. `BuildersToolMove`: position and rotation. Requires room rights or `acc_anyroomowner`. |
| **Wired Tools** | `Wired*` | Room wired settings, runtime monitor, user variables, inspect and move. Restricted to the ranks holding `acc_wired_tools`. |
| **Catalog / HC** | 352 · 9360 | HC extension confirmation; hot looks (`olympus_hot_looks`). |
| **Badges** | 2895 / 3228 · 9370 · 9380-9382 | `BadgeInfo`: owners and rarity. Leaderboard: eight boards from `users_badges`, `common / rare / epic / legendary / mythical / unique` rarity by owner count (`olympus.badge_leaderboard.rarity.*_max_owners` thresholds), up to `entries_per_board` entries, requester's rank even when off the board. Replaces the HTTP API previously in the CMS. Staff badge manager (`BadgeAdmin`, `acc_badges_manage`): every badge page by page with code, owner count and rarity; a rarity picked there is stored in `olympus_badge_rarity` and replaces the computed one in the leaderboard and in the badge display furni; an upload goes through the custom badge pipeline. |
| **Hotel view** | 9409-9414 · 9418 / 9419 | Landing editable from the client: scene, five slots, Hall of Fame, polls with reset, save (`acc_hotelview_edit`). Community goal: metric (respects, online hours, achievement score, members, votes, users online), target, deadline, reward; server-computed progress refreshed periodically. Auto-seed on empty tables. Day/night background cycle (`background_schedule`, clock windows in the `olympus.hotelview.timezone` zone, default `Europe/Rome`): time comes from NTP (`olympus.hotelview.ntp.server`, default `pool.ntp.org`, hourly resync) and travels in the landing packet, never from the client clock; when NTP does not answer the host clock stands in and a warning is logged. Hall of Fame size in `hall_of_fame_count` (1-20, default 10), used as the `LIMIT` of the ranking queries and read from the save packet as an optional trailing int. Artwork folder (`ReceptionImages`, `acc_hotelview_edit`): file list and upload of `<assets>/images/reception` over the game socket, the assets folder being the one of the setup or, failing that, the one holding the badge album; png, gif, webp or jpg up to 4 MB, sent in chunks each acknowledged before the next, bytes checked against the extension, existing files never overwritten. |
| **Identity** | 7002 / 7003 / 7005 · 7011-7019 | Nick icons: catalog, purchase, enable, display order; rebroadcast in `RoomUnitCustomization`. Name prefixes: catalog and owned tables, `olympus.prefix.*` settings (length, owned limit, prices, blacklist), purchase from the catalog or custom (`PrefixRules`, `PrefixPricing`), activation, deletion; a refusal answers with its reason; the active prefix travels with the room unit and the profile. |
| **Infostand** | 1031 | Decoration (background, platform, overlay, card, border) saved per user and rebroadcast with the nick icon. |
| **Battle Pass** | 4820-4827 | `BattlePassManager`: seasons, tiers on a free and a premium track (premium claimed with an active HC subscription), per-user progress, reward claim (badges, furni, currency). Tasks with one counter per user: `visit_rooms`, `chat`, `dance`, `wave`, `respect`, `purchase`, `login_days`, `online_time`, `add_friend`, `trade`, `photo`, `vote_room`, `achievement`. Season editor behind `acc_battlepass_manage` (default 0): the admin packets (4823-4826) are checked server-side and a save is refused as a whole on one invalid row. Own migration. |
| **Fortune wheel** | 9301-9305 · 9401-9404 | `WheelManager`: weighted prizes from `wheel_prizes` (credits, points, furni, badge, extra spins, nothing), one free spin per day (`wheel.free_spins_per_day`), paid extra spins (`wheel.spin_cost`, `wheel.spin_cost_type`, `-1` = credits), last 50 winners, in-client prize editor behind `acc_wheeladmin`; own migration. |
| **SnowStorm** | 6000-6015 · 6027-6030 · 5001-5029 · 741 / 1458 / 3171 / 3259 · 980 / 391 · 1776 / 2691 | `SnowWarManager`: engine ported from Polaris-Emulator 4.2.134 (GPL-3.0) to Arcturus 3.5.5 in `com.myares.olympus.snowwar`. Fixed-tick game loop, one lobby queue per arena, rematch with the same teams, skill levels, block after leaving a game (`gamecenter.game.leave.block.seconds`), idle players removed (`gamecenter.snowwar.idle.*`), scores written off the game thread, all-time / weekly / friends / group leaderboards, daily free games (`gamecenter.games.free.daily`) plus game tokens sold from `snowwar_token_offers`, friend bar activity (`hotel.friendbar.activity.games`, honours hidden-online, ignores and blocks), arena editor behind `acc_snowwar_arena_build` with `:snowwarsave` (`cmd_snowwar_save`). Official arenas 8 / 9 / 11 shipped in the jar; own migration (`snowwar_arenas`, `snowwar_scores`, `snowwar_token_offers`, `snowwar_game_tokens`, settings, texts, the two permission columns). Leaderboards use window functions (MariaDB 10.2+ / MySQL 8); the engine uses Java 16 APIs and runs on the JDK 21 of the stack. |
| **Camera** | 1982… | Room photos and thumbnails on disk (`RoomPictureFile`, `RoomThumbnailFile`), served by the asset server. |
| **Discord** | 10300… | OAuth2: `code` exchange with Discord, id storage, status, unlink. |
| **Commands** | 4050 | `AvailableCommandsComposer`: commands available to the user with every alias, including the commands without a permission (`:sit`, `:about`, …). |
| **Rare values** | `RareValuesCatalog` | Rare values catalog. |
| **Permissions** | `UserPermissionsExtension` | Hand item and housekeeping permissions per rank, with dedicated migrations. Arcturus 3.5.5 does not send the permission map to the client. |

### Integration

- Plugins are enabled before the `GameServer` is created: packet registration happens on `EmulatorLoadedEvent`. Single `install()`, also used by hot reload in `onEnable`.
- Stock handlers replaced and new handlers added in `PacketManager`'s `incoming` map.
- Custom packet headers identical to the renderer's (`OlympusMessages`).
- Configuration in `emulator_settings`, `olympus.*` prefix (`olympus.badge_leaderboard.cache_seconds`, `olympus.badge_leaderboard.entries_per_board`, `olympus.badge_leaderboard.rarity.*_max_owners`, Discord keys, …), plus `ws.nitro.host / port / ip.header` and `websockets.whitelist`, `olympus.ui.enabled / host / port / dir / assets.dir / public.url`. Reloaded on `EmulatorConfigUpdatedEvent`.
- Badge folder: set from the hotel setup (assets step, «Assets folder on the server»: the folder **on the emulator's machine** that the web server serves as the assets URL, writable by the user running the emulator), which stores `<folder>/c_images/album1584` in `olympus.badges.custom.dir`; the key is seeded empty. The field is not shown when the plugin hosts the assets itself (`olympus.ui.assets.dir`). The staff badge manager (`:badgeslist`, 9380-9382) offers the upload only when that folder exists and is writable; players' custom badges are written to the same folder. Emulator and web server on different machines or containers: mount a shared volume.
- User content folders: set from the hotel setup (assets step, «Website public folder on the server»: the folder **on the emulator's machine** that the web server publishes as the root of the site). Photos, room thumbnails and voice messages are stored in its `usercontent/` right away; the group badge parts (`usercontent/badgeparts/badgepart_*.png`) are read by the emulator at start-up. The folder is proposed only when the current photo folder follows that layout and exists on this machine: a stock database carries the paths of the server it was exported from.
- Behind a proxy: the setup (emulator step, «Player IP address») stores the header carrying the real address in `ws.nitro.ip.header` and applies it without a restart; the headers found on the setup request (`CF-Connecting-IP`, `X-Real-IP`, `X-Forwarded-For`) are marked. When the address the browser reached the emulator at differs from the one the emulator sees, the page sends it and it is stored in `olympus.ui.public.url`.
- Build: `stack\plugin-build.ps1` compiles with Maven against `arcturus/target/Habbo-3.5.5-jar-with-dependencies.jar` (Java 8 target), runs the tests and copies the jar to `arcturus/plugins/`. On a stock Arcturus: copy `Olympus-UI-by-MyAres-*.jar` into `plugins/`.
- Do not replace the jar while the emulator is running: the JVM loads classes lazily and a hot-swapped jar causes `ZipException` / `NoClassDefFoundError` in the first handlers not yet loaded. The build script parks the jar in `stack/builds/` when it detects a running emulator.
- `plugin.json`: `name` "Olympus UI" without `author` (`:plugins` prints `name + " By " + author`). Centralised `DisconnectReasons`. Octane → Olympus-UI rebrand in comments and banner.
- Licence: GPL-3.0 (`LICENSE`). The SnowStorm engine derives from Polaris-Emulator (GPL-3.0); the vendored jBCrypt keeps its ISC licence.

### Other CMSs

- No AtomCMS table, route or setting is read. From the CMS the plugin needs only what it writes in the Arcturus `users` table: `auth_ticket` (login) and `password` (hotel setup). Verified on AtomCMS only.
- Login: the plugin does not serve `/api/auth/*`; the CMS writes `users.auth_ticket` and opens the client with `?sso=<ticket>`.
- Hotel setup: unlocked by the account behind the ticket (rank ≥ `olympus.ui.setup.min.rank`) typing its password again, checked against a bcrypt hash (`$2a$`, `$2b$`, `$2x$`, `$2y$`). A CMS with another hash format gets `password_hash_unsupported`: use the one-time setup token printed in the emulator log.
- Site discovery: the `Origin` header of the page that hosts the client gives `url.prefix`, `asset.url` and `gamedata.url`, and its host is added to `websockets.whitelist`. Nothing to configure per CMS.
- Folders: «Website public folder on the server» is the public root of whatever CMS is installed (`usercontent/` is created there); «Assets folder on the server» is the folder published as `nitro-assets`.
- Without a web server for the files: `olympus.ui.dir` (client build) and `olympus.ui.assets.dir` (`/nitro-assets/*`) make the plugin serve them. The login ticket still comes from a CMS.

---

## 🇮🇹

### Download

- Jar già compilato: [Releases](https://github.com/myaresdev/Olympus-UI-plugin/releases/latest) → `Olympus-UI-by-MyAres-<versione>.jar`. Per usare il plugin non serve clonare né compilare i sorgenti.
- Installazione: a emulatore fermo, copiare il jar in `plugins/` di Arcturus Morningstar 3.5.5 e rimuovere `NitroWebsockets-*.jar` (il WebSocket lo apre il plugin). Tabelle e colonne `olympus_*` vengono create al primo avvio.
- Runtime: l'emulatore deve girare su Java 16 o successivo (il plugin usa API Java 16); lo stack lo esegue su JDK 21.
- Ogni release è compilata con `mvn package` dal tag a cui è associata; lo SHA-256 del jar è nelle note della release. Licenza GPL-3.0: i sorgenti di una release sono questo repository a quel tag.

### Override di handler stock

Arcturus non espone hook sui pacchetti in uscita. Gli handler stock da correggere vengono sostituiti tramite `PacketOverrides.replaceHandler` (riflessione sul campo privato `PacketManager.incoming`), senza modificare il sorgente dell'emulatore.

- `RequestInitFriends` (2781), `SearchUser` (1210): il look veniva inviato solo per gli utenti online (retaggio del client Flash); gli amici offline comparivano senza avatar. Il look è sempre incluso.
- `UserWearBadge` (644): cinque distintivi fissi → legge `hotel.badges.max.slots` e si ferma a fine pacchetto.
- `SaveWardrobe` (800): guardaroba limitato agli slot 0-8 → qualsiasi slot valido; look vuoto = cancellazione dello slot; l'UPDATE aggiorna anche il genere.
- `RenderRoomThumbnail` / `RenderRoomPicture`: Arcturus 3.5.5 inoltra le foto a un camera server esterno non più esistente («camera disabilitata»). Le foto vengono salvate su file nella cartella configurata.
- `DeleteInventoryItems` (10018): il pacchetto del cestino dell'inventario non aveva handler. Portato da Polaris.
- `RequestRoomSettings` / `RequestRoomBannedUsers`: accessibili anche con `acc_anyroomowner`.
- `HabboClubExtendConfirm` (352): conferma di estensione HC, assente lato server.
- `FloorPlanSaveEvent` (875): l'handler stock rifiutava ogni pianta che toccasse una casella sotto un furno. Una variazione di quota sposta il furno della stessa misura, insieme a ciò che vi è appoggiato; per una casella eliminata l'ultimo campo del pacchetto decide fra inventario del proprietario e furno lasciato dov'è; una pianta ridotta viene allargata con caselle vuote fino ai furni lasciati sul posto. Una porta fuori dalla mappa o fuori da una casella viene rifiutata prima di spostare qualsiasi furno.

### WebSocket

Sostituisce `NitroWebsockets-3.2.jar`.

- Stessi event loop del GameServer, nessun thread aggiuntivo.
- Handler `@Sharable` dove privi di stato; whitelist Origin parsata una sola volta.
- Nessun `LoggingHandler` né `GamePolicyDecoder` per connessione; bootstrap dell'emulatore non modificato.
- TLS automatico se esistono `ssl/cert.pem` e `ssl/privkey.pem`.
- Messaggi frammentati ricomposti (`WebSocketFrameAggregator`) prima dei decoder di gioco: Chromium divide un messaggio oltre ~128 KiB in frame di continuazione, quindi una foto di stanza grande non arrivava al suo handler.
- Pipeline dettagliata nella sezione in fondo al file.

### Starter kit (API di setup e configurazione del client)

Package `com.myares.olympus.ui`. Ogni cosa resta a casa propria: il client (Olympus UI) e gli asset Nitro stanno sul web server del CMS, l'emulatore espone solo l'API di setup e i due file di configurazione del client. La UI li legge da qui (`client-mode.json` → `emulatorConfigBaseUrl: http://<emulatore>:8088/configuration/`), e finché il setup non è fatto mostra il wizard all'URL del CMS.

- `UiHttpServer`: Netty su `olympus.ui.host:olympus.ui.port` (default `0.0.0.0:8088`; **non** 3000, che è il listener TCP stock `game.port`), stessi event loop del websocket, bootstrap proprio, letture da disco su un pool dedicato di 4 thread. Parte se `olympus.ui.enabled` (default `1`). TLS con gli stessi `ssl/cert.pem` + `ssl/privkey.pem` del websocket.
- Rotte: `/configuration/renderer-config.json` e `/configuration/ui-config.json` → `SetupStore`, con CORS per qualunque origine (la pagina sta sul CMS); `/api/setup/*`; `/` → avviso testuale. Opzionali, solo se le chiavi sono impostate: `olympus.ui.dir` → serve anche la build della UI (fallback SPA), `olympus.ui.assets.dir` → `/nitro-assets/*` (attesi `bundled/` e `gamedata/`); `/usercontent/camera/*`, `/usercontent/camera/thumbnail/*`, `/usercontent/voice/*` → le cartelle `imager.location.output.*` dove il plugin salva foto e vocali.
- `SetupStore`: i due file (più `setup.json`) vivono in `olympus.ui.configuration.dir` (default `plugins/olympus-ui/`). Finché non esistono, la UI riceve il template nel jar (`src/main/resources/templates/`) con i valori scoperti da `DiscoveredDefaults` (`RequestOrigin`: header `Host`, oppure `X-Forwarded-Proto`/`X-Forwarded-Host`/`X-Forwarded-Port` quando c'è un reverse proxy o Cloudflare davanti → `socket.url`, `api.url`, `setup.api.url`; con `https` pubblico il WebSocket proposto è `wss`; l'header `Origin` della pagina dà il sito → `url.prefix`, `asset.url`, `gamedata.url`, … puntano al CMS, a meno che `olympus.ui.assets.dir` sia impostato) e `setup.completed: false`: il client mostra la pagina di setup invece dell'hotel. `olympus.ui.public.url` sostituisce schema, host e porta quando il proxy non manda gli header.
- API: `GET /api/setup/state` (stato, valori scoperti, versione emulatore, assets presenti, cartella scrivibile; `site` = cartella del sito in cui finiscono i contenuti degli utenti, `proxy` = header IP in uso, header di proxy presenti nella richiesta e `olympus.ui.public.url`); `POST /api/setup` con `{ "renderer": {…}, "ui": {…}, "assets": { "dir": "…" }, "site": { "dir": "…" }, "proxy": { "ip.header": "…", "public.url": "…" } }` (override per chiave sul template, scrittura atomica, aggiunge l'host della pagina alla `websockets.whitelist` e la persiste; `assets.dir` è la cartella degli asset sulla macchina dell'emulatore: `AssetsFolder` la verifica e scrive `<dir>/c_images/album1584` in `olympus.badges.custom.dir`; `site.dir` è la cartella pubblica del sito sulla macchina dell'emulatore: `SiteFolder` vi crea `usercontent/camera/thumbnail`, `usercontent/voice` e `usercontent/badgeparts/generated` e scrive `imager.location.output.camera / thumbnail / voice`, `imager.location.badgeparts`, `imager.location.output.badges`, `camera.url` (`<sito>/usercontent/camera/`) e `voice.url` (`<emulatore>/usercontent/voice/`); `proxy["ip.header"]` → `ws.nitro.ip.header`, vuoto per la connessione diretta; `proxy["public.url"]` → `olympus.ui.public.url`. Ogni risposta viene verificata prima di scrivere: una rifiutata risponde 400 con `folder_not_found`, `badge_folder_unusable`, `usercontent_unwritable`, `invalid_ip_header` o `invalid_public_url` e non viene scritto nulla); `POST /api/setup/reset`; `GET /api/setup/probe?url=` (HEAD lato server, evita i falsi negativi CORS); `GET /api/setup/assets-folder?dir=` (stessa verifica del salvataggio, `{ dir, ok, error }` con `folder_not_found` o `badge_folder_unusable`); `GET /api/setup/site-folder?dir=` (idem, con `folder_not_found` o `usercontent_unwritable`). Le scritture passano da `SetupAuthorization` (anche da loopback): header `X-Olympus-Setup-Token` con un token di sessione ottenuto da `POST /api/setup/auth` `{ "sso", "password" }` (l'account dietro `users.auth_ticket = sso` deve avere `rank >= olympus.ui.setup.min.rank`, default 7, e confermare la propria password; hash bcrypt `$2y$`/`$2a$`/`$2b$` verificati con jBCrypt vendorizzato in `com.myares.olympus.vendor.jbcrypt`, licenza ISC; 5 errori per IP → blocco di 2 minuti; sessione valida 30 minuti), **oppure** il token stampato nel log all'avvio. `GET /api/setup/state?sso=` restituisce in `auth` chi è l'account e se il rank basta, così la pagina chiede la password alla persona giusta.
- Un setup nuovo attiva il game center (`game.center.enabled: true` nel template di `ui-config.json`): SnowStorm è incluso nel plugin. Se il file di configurazione non può essere scritto, `SetupApi.save` ripristina le impostazioni precedenti, così memoria e disco non divergono.
- Test JUnit: `StaticFiles` (traversal, MIME, index), `DiscoveredDefaults`, `ConfigTemplates`, `SetupStore`, `SetupAuthorization`.

### VPS

- Porte: `olympus.ui.port` (default `8088`: API di setup e i due file di configurazione del client) e `ws.nitro.port` (default `2096`: socket di gioco), aperte entrambe all'avvio dell'emulatore; il browser dei giocatori deve raggiungerle tutte e due.
- Client: `client-mode.json` → `emulatorConfigBaseUrl` = indirizzo pubblico dell'emulatore + `/configuration/` (`https://hotel.example:8443/configuration/`, oppure `https://hotel.example/emu/configuration/` dietro il proxy descritto sotto). Il wizard chiama `/api/setup/*` allo stesso indirizzo.
- Sito in `https`: da una pagina `https` il browser blocca `http://` e `ws://` (contenuto misto), quindi serve TLS su entrambe le porte. `ssl/cert.pem` + `ssl/privkey.pem` accanto all'emulatore (le due porte passano a `https` / `wss`; i file vengono letti solo all'avvio: riavviare dopo il rinnovo del certificato) oppure un reverse proxy che termina il TLS.
- Cloudflare con proxy attivo inoltra solo queste porte. HTTP: `80`, `8080`, `8880`, `2052`, `2082`, `2086`, `2095`. HTTPS: `443`, `2053`, `2083`, `2087`, `2096`, `8443`. La `2096` passa, la `8088` no: impostare `olympus.ui.port` su una porta dell'elenco (`8443`) o far passare entrambe le porte da nginx sulla `443`. Indirizzo dei giocatori: `CF-Connecting-IP` (setup, passo emulatore → `ws.nitro.ip.header`).
- nginx sulla `443` davanti a entrambe le porte:

  ```nginx
  location /emu/ {
      proxy_pass http://127.0.0.1:8088/;
      proxy_set_header Host $host;
      proxy_set_header X-Forwarded-Proto $scheme;
      proxy_set_header X-Forwarded-Host $host;
      proxy_set_header X-Real-IP $remote_addr;
  }

  location /ws {
      proxy_pass http://127.0.0.1:2096;
      proxy_http_version 1.1;
      proxy_set_header Upgrade $http_upgrade;
      proxy_set_header Connection "upgrade";
      proxy_set_header X-Real-IP $remote_addr;
      proxy_read_timeout 3600s;
  }
  ```

  `emulatorConfigBaseUrl` = `https://hotel.example/emu/configuration/`; socket = `wss://hotel.example/ws` (l'handshake accetta qualsiasi percorso), da scrivere nel passo emulatore, dove la proposta termina con `:2096`; indirizzo dei giocatori: `X-Real-IP`.
- Proxy che non inoltra gli header `X-Forwarded-*`: l'emulatore vede `127.0.0.1`. La pagina invia l'indirizzo raggiunto dal browser (scritto in `olympus.ui.public.url`) e il socket viene proposto su quell'host anziché su `ws://127.0.0.1:2096`.
- Prova di connessione del wizard: l'host della pagina entra in `websockets.whitelist` allo sblocco del setup (password o token), non solo al salvataggio. Prima di allora la whitelist di default (`localhost`) rifiuta l'handshake da ogni altro host.
- Socket sbagliato già salvato (il client si ferma su «Il client non raggiunge l'emulatore»): cancellare `renderer-config.json` e `ui-config.json` in `plugins/olympus-ui/` (la loro presenza viene verificata a ogni richiesta, senza riavvio) e ricaricare il client, oppure `POST /api/setup/reset` con `X-Olympus-Setup-Token`. Il token di avvio compare nel log solo finché il setup è da fare.

### Cache

- Classifica distintivi: snapshot ricostruito ogni `olympus.badge_leaderboard.cache_seconds` (default 300) da `users_badges`, utenti caricati a blocchi di 500.
- Hot looks, stanze ufficiali e valori rari seguono lo stesso schema.

### Schema del database

- `SchemaSupport` crea al boot tabelle e colonne `olympus_*` mancanti: menzioni, Battle Pass, stile furni, tile camminabile, blocchi utente, hot looks, look a strati, permessi hand item e housekeeping.
- Le colonne `look` vengono allargate se ancora al `varchar(256)` stock (i look a strati ripetono i set type nella figure string).
- Le migrazioni delle singole funzioni aggiungono tabelle e colonne proprie: `olympus_room_surface_style`, `olympus_room_ambient`, `olympus_gram_posts / likes / comments / follows`, `olympus_badge_rarity`, prefissi del nome, compiti e flag premium del Battle Pass, `hall_of_fame_count`.
- Idempotente: su un database Polaris già popolato le tabelle esistenti vengono solo completate.

### Test

JUnit sulle componenti pure: whitelist Origin, mascheramento chat, stato coda stanza, batch marketplace, badge info, decorazione infostand, permessi, file foto, comandi disponibili, hot looks, stanze ufficiali, livello profilo.

### Funzionalità

| Area | Header | Descrizione |
|---|---|---|
| **Amici** | 4910 | `FriendRooms`: per ogni stanza con amici online invia id, nome, proprietario, utenti/max e presenti. Alimenta la tab «In stanza» del cassetto amici. Non usa `RoomManager.getRoomsWithFriendsIn`, che filtra per diritti. |
| **Console** | — | Spunte di lettura (`MarkConsoleRead`) e «sta scrivendo» (`ConsoleTyping`) nella chat privata. |
| **Messenger** | 4900-4906 | `OlympusMessenger`: chat privata persistente dietro il messenger del telefono, salvata in `messenger_messages` (schema della cronologia di Polaris). Arcturus scarta un messaggio privato diretto a un amico offline: qui il destinatario lo riceve subito se online, altrimenti come cronologia non letta al login successivo. Conferma di invio; il mittente può nascondere un proprio messaggio per tutti entro 120 secondi (`deleted_at`); un utente svuota una conversazione solo dal proprio lato (`messenger_members.cleared_before_id`). Dal database non viene cancellato nulla. |
| **Gram** | 4850-4865 | `Gram`: l'app `<hotel>gram` del telefono. Un post è una foto della camera (pubblicata all'acquisto della foto o scelta fra le foto che il giocatore possiede come furni) oppure un testo breve. Feed degli amici e feed esplora, like, commenti, profilo con «Segui», nuovi post ritrasmessi agli utenti online. |
| **Menzioni** | 4803… | Portate da Polaris: `@nome` in chat genera una notifica; elenco con letto/eliminato, preferenze per utente, permesso dedicato per le menzioni di massa. Tabelle e chiavi `mentions.*` create se mancanti. |
| **Profilo** | 3265 · 2388 · 9415 | Stato online, livello e profilo nascosto (stessa coda di Polaris); impostazioni del menu «Io»; privacy con quarto flag. |
| **Blocco utenti** | 485 / 697 / 1886 | Tabella `olympus_user_blocks`: lista, blocca, sblocca, esito. |
| **Preferenze** | 2506 · 818 · 1226 | Preferenze chat, indicatore online e wired whisper su `users_settings`. |
| **Filtro parole** | 3883 / 3333 · 145 / 68 / 1996 | Filtro personale: lettura, aggiunta, rimozione; `ChatMasking` maschera le parole nei messaggi in arrivo. |
| **Sessione** | 4000 | `DisconnectReasons`: motivo della disconnessione (ban, kick, doppia sessione, …) inviato prima della chiusura. |
| **Chat** | 4090 · 4091 | `ChatAttachments`: GIF (URL con whitelist `static*.klipy.com`) e messaggi vocali (salvati su file, limiti di durata e dimensione) come messaggi di stanza con bolla dedicata. |
| **Marketplace** | `MarketplaceBatch` | Ritira tutte le offerte, ritira le scadute, vendita multipla in un pacchetto. |
| **Stanza** | 7020 / 7021 · 2312 / 3093 / 2208 · 1229 / 438 · 347 | `RoomPaintReset` (rimuovi sfondo / pittura), `RoomQueue` (coda con stato e cambio coda), stanze ufficiali, `WiredEnvironment`. |
| **Superfici stanza** | 4835 / 4836 | `RoomSurfaceStyleManager`: opacità e tinta di pavimento e pareti e colore dietro la stanza, per stanza, in `olympus_room_surface_style`; inviate all'ingresso, salvate e ritrasmesse con i diritti sulla stanza o `acc_anyroomowner`. Il ripristino della pittura invia `0.0`, che il renderer disegna con le superfici predefinite configurate. |
| **Atmosfera stanza** | 4837 / 4838 | `RoomAmbientManager`: correzione colore per stanza (grado fisso o ciclo giornaliero sull'ora dell'hotel) in `olympus_room_ambient`, impostata da chi ha i diritti nella stanza. |
| **Ingombro furni** | `FootprintHook` | Furni che occupano tile non rettangolari: il furni li dichiara (`olympusFootprint`) e ogni stanza riceve una `FootprintTileCache`. |
| **Habbicon** | 9417 / 9410 | L'habbicon scelto nella barra della chat viene ritrasmesso alla stanza e disegnato sopra l'avatar; vale come parlare, quindi un utente o una stanza mutati non mostrano nulla. |
| **Statistiche emulatore** | 9470 | `EmuStats`: un'istantanea per richiesta per la finestra dello staff (memoria, CPU, thread, utenti, stanze, pool di connessioni), riservata a `acc_modtool_room_info`. |
| **Builders Tool** | 4830-4833 | `FurniStyleManager`: opacità, scala, offset e tinta per item in `olympus_furni_style`, caricati per stanza e ritrasmessi all'ingresso; ambito «tutta la stanza» con maschera. `WalkTileManager`: altezza di cammino tramite item nascosto `olympus_walk_tile` (interazione nativa `tile_walkmagic`), rimosso alla raccolta del furno. `BuildersToolMove`: posizione e rotazione. Richiede diritti sulla stanza o `acc_anyroomowner`. |
| **Wired Tools** | `Wired*` | Impostazioni wired della stanza, monitor runtime, variabili utente, inspect e move. Riservati ai rank con `acc_wired_tools`. |
| **Catalogo / HC** | 352 · 9360 | Conferma estensione HC; hot looks (`olympus_hot_looks`). |
| **Distintivi** | 2895 / 3228 · 9370 · 9380-9382 | `BadgeInfo`: proprietari e rarità. Classifica: otto classifiche da `users_badges`, rarità `common / rare / epic / legendary / mythical / unique` per numero di possessori (soglie `olympus.badge_leaderboard.rarity.*_max_owners`), fino a `entries_per_board` voci, rank del richiedente anche fuori classifica. Sostituisce l'API HTTP in precedenza nel CMS. Gestione distintivi dello staff (`BadgeAdmin`, `acc_badges_manage`): tutti i distintivi a pagine con codice, numero di possessori e rarità; una rarità scelta lì viene salvata in `olympus_badge_rarity` e sostituisce quella calcolata nella classifica e nel furno badge display; il caricamento passa dalla pipeline dei distintivi personalizzati. |
| **Hotel view** | 9409-9414 · 9418 / 9419 | Landing modificabile dal client: scena, cinque slot, Hall of Fame, voti con reset, salvataggio (`acc_hotelview_edit`). Obiettivo di comunità: metrica (rispetti, ore online, punteggio traguardi, iscritti, voti, utenti online), target, scadenza, premio; progresso calcolato dal server e aggiornato periodicamente. Seed automatico su tabelle vuote. Ciclo giorno/notte dello sfondo (`background_schedule`, finestre orarie nel fuso `olympus.hotelview.timezone`, default `Europe/Rome`): l'ora viene da NTP (`olympus.hotelview.ntp.server`, default `pool.ntp.org`, risincronizzazione oraria) e viaggia nel pacchetto landing, mai dall'orologio del client; senza risposta NTP fa fede l'orologio dell'host, con warning nel log. Numero di posizioni della Hall of Fame in `hall_of_fame_count` (1-20, default 10), usato come `LIMIT` delle query di classifica e letto dal pacchetto di salvataggio come intero finale facoltativo. Cartella degli artwork (`ReceptionImages`, `acc_hotelview_edit`): elenco dei file e caricamento in `<asset>/images/reception` via socket di gioco, dove la cartella degli asset è quella del setup o, in mancanza, quella che contiene l'album dei distintivi; png, gif, webp o jpg fino a 4 MB, inviati a blocchi ciascuno confermato prima del successivo, byte verificati rispetto all'estensione, file esistenti mai sovrascritti. |
| **Identità** | 7002 / 7003 / 7005 · 7011-7019 | Nick icon: catalogo, acquisto, attivazione, ordine di visualizzazione; ritrasmesse in `RoomUnitCustomization`. Prefissi del nome: tabelle del catalogo e dei prefissi posseduti, chiavi `olympus.prefix.*` (lunghezza, limite di prefissi posseduti, prezzi, blacklist), acquisto dal catalogo o personalizzato (`PrefixRules`, `PrefixPricing`), attivazione, eliminazione; un rifiuto risponde con il motivo; il prefisso attivo viaggia con la room unit e con il profilo. |
| **Infostand** | 1031 | Decorazione (sfondo, pedana, overlay, card, bordo) salvata per utente e ritrasmessa con la nick icon. |
| **Battle Pass** | 4820-4827 | `BattlePassManager`: stagioni, tier su un binario gratuito e uno premium (il premium si riscatta con abbonamento HC attivo), progresso per utente, riscatto premi (badge, furni, valuta). Compiti con un contatore per utente: `visit_rooms`, `chat`, `dance`, `wave`, `respect`, `purchase`, `login_days`, `online_time`, `add_friend`, `trade`, `photo`, `vote_room`, `achievement`. Editor delle stagioni dietro `acc_battlepass_manage` (default 0): i pacchetti di gestione (4823-4826) sono verificati lato server e un salvataggio viene rifiutato per intero per una sola riga non valida. Migrazione propria. |
| **Ruota della fortuna** | 9301-9305 · 9401-9404 | `WheelManager`: premi pesati da `wheel_prizes` (crediti, punti, furni, badge, giri extra, nulla), un giro gratuito al giorno (`wheel.free_spins_per_day`), giri extra a pagamento (`wheel.spin_cost`, `wheel.spin_cost_type`, `-1` = crediti), ultimi 50 vincitori, editor premi in client dietro `acc_wheeladmin`; migrazione propria. |
| **SnowStorm** | 6000-6015 · 6027-6030 · 5001-5029 · 741 / 1458 / 3171 / 3259 · 980 / 391 · 1776 / 2691 | `SnowWarManager`: motore portato da Polaris-Emulator 4.2.134 (GPL-3.0) su Arcturus 3.5.5 in `com.myares.olympus.snowwar`. Ciclo di gioco a tick fisso, una coda di lobby per arena, rivincita con le stesse squadre, livelli di abilità, blocco dopo l'abbandono (`gamecenter.game.leave.block.seconds`), rimozione dei giocatori inattivi (`gamecenter.snowwar.idle.*`), punteggi scritti fuori dal thread di gioco, classifiche generale / settimanale / amici / gruppi, partite gratuite giornaliere (`gamecenter.games.free.daily`) e gettoni venduti da `snowwar_token_offers`, attività nella barra amici (`hotel.friendbar.activity.games`, rispetta online nascosto, ignorati e bloccati), editor delle arene dietro `acc_snowwar_arena_build` con `:snowwarsave` (`cmd_snowwar_save`). Arene ufficiali 8 / 9 / 11 incluse nel jar; migrazione propria (`snowwar_arenas`, `snowwar_scores`, `snowwar_token_offers`, `snowwar_game_tokens`, impostazioni, testi, le due colonne permesso). Le classifiche usano le window function (MariaDB 10.2+ / MySQL 8); il motore usa API Java 16 e gira sul JDK 21 dello stack. |
| **Camera** | 1982… | Foto e miniature stanza su file (`RoomPictureFile`, `RoomThumbnailFile`), servite dall'asset server. |
| **Discord** | 10300… | OAuth2: scambio del `code` con Discord, salvataggio dell'id, stato, scollegamento. |
| **Comandi** | 4050 | `AvailableCommandsComposer`: comandi disponibili all'utente con tutti gli alias, compresi i comandi senza permesso (`:sit`, `:about`, …). |
| **Valori rari** | `RareValuesCatalog` | Catalogo dei valori rari. |
| **Permessi** | `UserPermissionsExtension` | Permessi hand item e housekeeping per rank, con migrazioni dedicate. Arcturus 3.5.5 non invia la mappa permessi al client. |

### Integrazione

- I plugin vengono abilitati prima della creazione del `GameServer`: la registrazione dei pacchetti avviene su `EmulatorLoadedEvent`. `install()` unico, usato anche dall'hot reload in `onEnable`.
- Handler stock sostituiti e handler nuovi aggiunti nella mappa `incoming` di `PacketManager`.
- Header dei pacchetti custom identici a quelli del renderer (`OlympusMessages`).
- Configurazione in `emulator_settings`, prefisso `olympus.*` (`olympus.badge_leaderboard.cache_seconds`, `olympus.badge_leaderboard.entries_per_board`, `olympus.badge_leaderboard.rarity.*_max_owners`, chiavi Discord, …), più `ws.nitro.host / port / ip.header` e `websockets.whitelist`, `olympus.ui.enabled / host / port / dir / assets.dir / public.url`. Ricaricata su `EmulatorConfigUpdatedEvent`.
- Cartella dei distintivi: si imposta dal setup dell'hotel (passo asset, «Cartella degli asset sul server»: la cartella **della macchina dell'emulatore** che il web server serve come URL degli asset, scrivibile dall'utente che esegue l'emulatore), che scrive `<cartella>/c_images/album1584` in `olympus.badges.custom.dir`; la chiave nasce vuota. Il campo non compare quando il plugin ospita da sé gli asset (`olympus.ui.assets.dir`). La gestione distintivi dello staff (`:badgeslist`, 9380-9382) offre il caricamento solo se la cartella esiste ed è scrivibile; i distintivi personalizzati dei giocatori vengono scritti nella stessa cartella. Emulatore e web server su macchine o container diversi: serve un volume condiviso.
- Cartelle dei contenuti degli utenti: si impostano dal setup dell'hotel (passo asset, «Cartella pubblica del sito sul server»: la cartella **della macchina dell'emulatore** che il web server pubblica come radice del sito). Foto, miniature delle stanze e vocali vengono salvati subito nella sua `usercontent/`; le parti dei distintivi di gruppo (`usercontent/badgeparts/badgepart_*.png`) vengono lette dall'emulatore all'avvio. La cartella viene proposta solo se la cartella delle foto attuale segue quello schema ed esiste su questa macchina: un database di serie porta i percorsi del server da cui è stato esportato.
- Dietro un proxy: il setup (passo emulatore, «Indirizzo IP dei giocatori») scrive in `ws.nitro.ip.header` l'header che porta l'indirizzo reale e lo applica senza riavvio; gli header presenti nella richiesta del setup (`CF-Connecting-IP`, `X-Real-IP`, `X-Forwarded-For`) vengono segnalati. Se l'indirizzo con cui il browser ha raggiunto l'emulatore è diverso da quello che l'emulatore vede, la pagina lo invia e viene scritto in `olympus.ui.public.url`.
- Build: `stack\plugin-build.ps1` compila con Maven contro `arcturus/target/Habbo-3.5.5-jar-with-dependencies.jar` (target Java 8), esegue i test e copia il jar in `arcturus/plugins/`. Su un Arcturus stock: copiare `Olympus-UI-by-MyAres-*.jar` in `plugins/`.
- Non sostituire il jar con l'emulatore in esecuzione: la JVM carica le classi in modo lazy e un jar sostituito a caldo causa `ZipException` / `NoClassDefFoundError` nei primi handler non ancora caricati. Lo script di build parcheggia il jar in `stack/builds/` se rileva l'emulatore attivo.
- `plugin.json`: `name` «Olympus UI» senza `author` (`:plugins` stampa `name + " By " + author`). `DisconnectReasons` centralizzato. Rebrand Octane → Olympus-UI in commenti e banner.
- Licenza: GPL-3.0 (`LICENSE`). Il motore SnowStorm deriva da Polaris-Emulator (GPL-3.0); jBCrypt, incluso nei sorgenti, mantiene la propria licenza ISC.

### Altri CMS

- Nessuna tabella, rotta o impostazione di AtomCMS viene letta. Dal CMS il plugin richiede solo ciò che scrive nella tabella `users` di Arcturus: `auth_ticket` (accesso) e `password` (setup dell'hotel). Verificato solo su AtomCMS.
- Accesso: il plugin non serve `/api/auth/*`; il CMS scrive `users.auth_ticket` e apre il client con `?sso=<ticket>`.
- Setup dell'hotel: lo sblocca l'account del ticket (rank ≥ `olympus.ui.setup.min.rank`) reinserendo la password, verificata su un hash bcrypt (`$2a$`, `$2b$`, `$2x$`, `$2y$`). Un CMS con un altro formato di hash riceve `password_hash_unsupported`: usare il token di setup monouso stampato nel log dell'emulatore.
- Riconoscimento del sito: l'header `Origin` della pagina che ospita il client dà `url.prefix`, `asset.url` e `gamedata.url`, e il suo host viene aggiunto a `websockets.whitelist`. Nulla da configurare per CMS.
- Cartelle: «Cartella pubblica del sito sul server» è la radice pubblica del CMS installato, qualunque sia (vi viene creata `usercontent/`); «Cartella degli asset sul server» è la cartella pubblicata come `nitro-assets`.
- Senza un web server per i file: `olympus.ui.dir` (build del client) e `olympus.ui.assets.dir` (`/nitro-assets/*`) li fanno servire al plugin. Il ticket di accesso arriva comunque da un CMS.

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
