package com.myares.olympus.hotelview;

import com.eu.habbo.Emulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The clock the day/night cycles run on (hotel view background, room ambient). Neither the player's PC nor the
 * emulator host is trusted for it: the time comes from an NTP pool (SNTP, one UDP round
 * trip) and is kept as an offset against the JVM's monotonic clock, refreshed every hour.
 * Until the first successful sync, or when the pool is unreachable, the host clock stands
 * in and the gap is logged once.
 */
public final class HotelClock {
    private static final Logger LOGGER = LoggerFactory.getLogger(HotelClock.class);

    public static final String TIME_ZONE_KEY = "olympus.hotelview.timezone";
    public static final String NTP_SERVER_KEY = "olympus.hotelview.ntp.server";
    public static final String DEFAULT_TIME_ZONE = "Europe/Rome";
    public static final String DEFAULT_NTP_SERVER = "pool.ntp.org";

    private static final int NTP_PORT = 123;
    private static final int NTP_TIMEOUT_MS = 3000;
    private static final int NTP_RETRIES = 3;
    private static final long SYNC_INTERVAL_MS = 60L * 60L * 1000L;
    /* NTP timestamps count seconds from 1900-01-01, Unix from 1970-01-01. */
    private static final long NTP_UNIX_OFFSET_SECONDS = 2208988800L;

    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    /* Internet epoch millis minus System.nanoTime()/1e6 at the moment of the last sync. */
    private static volatile long offsetMillis;
    private static volatile boolean synced;

    private HotelClock() {}

    public static void start() {
        if (!STARTED.compareAndSet(false, true)) return;

        // Off the caller's thread: this runs while the emulator starts, and an unreachable NTP server
        // makes the first sync wait out every retry. Until it answers the host clock is used.
        Emulator.getThreading().run(new Runnable() {
            @Override
            public void run() {
                try {
                    sync();
                } finally {
                    Emulator.getThreading().run(this, SYNC_INTERVAL_MS);
                }
            }
        });
    }

    /** Unix epoch seconds now, from the internet when synced, from the host otherwise. */
    public static int nowSeconds() {
        return (int) (nowMillis() / 1000L);
    }

    public static long nowMillis() {
        if (!synced) return System.currentTimeMillis();
        return monotonicMillis() + offsetMillis;
    }

    public static boolean isSynced() {
        return synced;
    }

    /** IANA zone the schedule is written in; an invalid setting falls back to the default and is logged. */
    public static String timeZone() {
        String configured = Emulator.getConfig().getValue(TIME_ZONE_KEY, DEFAULT_TIME_ZONE).trim();
        if (configured.isEmpty()) return DEFAULT_TIME_ZONE;
        try {
            ZoneId.of(configured);
            return configured;
        } catch (DateTimeException e) {
            LOGGER.warn("Olympus UI -> {} = '{}' is not a valid zone id, using {}", TIME_ZONE_KEY, configured, DEFAULT_TIME_ZONE);
            return DEFAULT_TIME_ZONE;
        }
    }

    static void sync() {
        String server = Emulator.getConfig().getValue(NTP_SERVER_KEY, DEFAULT_NTP_SERVER).trim();
        if (server.isEmpty()) server = DEFAULT_NTP_SERVER;

        for (int attempt = 1; attempt <= NTP_RETRIES; attempt++) {
            try {
                long internetMillis = queryNtp(server);
                long drift = internetMillis - System.currentTimeMillis();
                offsetMillis = internetMillis - monotonicMillis();
                if (!synced) LOGGER.info("Olympus UI -> hotel clock synced with {} (host clock off by {} ms)", server, drift);
                synced = true;
                return;
            } catch (Exception e) {
                if (attempt == NTP_RETRIES) {
                    LOGGER.warn("Olympus UI -> hotel clock: {} unreachable ({}), {}", server, e.toString(),
                            synced ? "keeping the previous sync" : "using the host clock until it answers");
                }
            }
        }
    }

    /** One SNTP exchange: returns the server's transmit timestamp as Unix epoch millis, corrected for the round trip. */
    static long queryNtp(String server) throws Exception {
        byte[] buffer = new byte[48];
        buffer[0] = 0x1B; // LI = 0, VN = 3, Mode = 3 (client)

        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(NTP_TIMEOUT_MS);
            InetAddress address = InetAddress.getByName(server);
            long sentAt = System.nanoTime();
            socket.send(new DatagramPacket(buffer, buffer.length, address, NTP_PORT));
            DatagramPacket response = new DatagramPacket(buffer, buffer.length);
            socket.receive(response);
            long roundTripMillis = (System.nanoTime() - sentAt) / 1_000_000L;

            return transmitTimestampMillis(buffer) + roundTripMillis / 2;
        }
    }

    /** Transmit timestamp lives at bytes 40..47: 32 bits of seconds since 1900, 32 bits of fraction. */
    static long transmitTimestampMillis(byte[] packet) {
        long seconds = readUnsigned32(packet, 40);
        long fraction = readUnsigned32(packet, 44);
        if (seconds == 0) throw new IllegalStateException("empty NTP timestamp");

        return (seconds - NTP_UNIX_OFFSET_SECONDS) * 1000L + (fraction * 1000L) / 0x100000000L;
    }

    private static long readUnsigned32(byte[] packet, int offset) {
        return ((packet[offset] & 0xFFL) << 24) | ((packet[offset + 1] & 0xFFL) << 16)
                | ((packet[offset + 2] & 0xFFL) << 8) | (packet[offset + 3] & 0xFFL);
    }

    private static long monotonicMillis() {
        return System.nanoTime() / 1_000_000L;
    }
}
