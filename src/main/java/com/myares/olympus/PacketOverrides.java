package com.myares.olympus;

import com.eu.habbo.messages.PacketManager;
import com.eu.habbo.messages.incoming.MessageHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * PacketManager only exposes registerHandler, which refuses headers that are
 * already taken, and keeps the table private. Replacing a stock handler is
 * therefore only possible by reaching into that table.
 */
final class PacketOverrides {
    private static final Logger LOGGER = LoggerFactory.getLogger(PacketOverrides.class);

    private PacketOverrides() {
    }

    @SuppressWarnings("unchecked")
    static void replaceHandler(PacketManager packets, int header, Class<? extends MessageHandler> handler) throws Exception {
        Field field = PacketManager.class.getDeclaredField("incoming");
        field.setAccessible(true);

        Map<Integer, Class<? extends MessageHandler>> incoming = (Map<Integer, Class<? extends MessageHandler>>) field.get(packets);
        Class<? extends MessageHandler> previous = incoming.put(header, handler);

        LOGGER.info("Olympus UI -> header {}: {} replaces {}", header, handler.getSimpleName(), previous == null ? "nothing" : previous.getName());
    }
}
