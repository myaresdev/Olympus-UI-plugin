# Olympus UI by MyAres (plugin Arcturus Morningstar 3.5.5)

Lato server delle funzioni extra del client Olympus UI, senza toccare il sorgente dell'emulatore.

| Header | Cosa fa | Come |
|---|---|---|
| 4910 in/out | `RequestFriendRoomsEvent` -> `FriendRoomsComposer`: stanze in cui si trovano gli amici online (tab «In stanza» del cassetto amici) | handler nuovo, `PacketManager.registerHandler` |
| 2781 | `RequestInitFriendsEvent`: il look viene inviato anche per gli amici offline | sostituzione dell'handler stock (riflessione su `PacketManager.incoming`) |
| 1210 | `SearchUserEvent`: idem per i risultati della ricerca | sostituzione dell'handler stock |
| 644 | `UserWearBadgeEvent`: accetta `hotel.badges.max.slots` slot invece di 5 fissi | sostituzione dell'handler stock |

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
