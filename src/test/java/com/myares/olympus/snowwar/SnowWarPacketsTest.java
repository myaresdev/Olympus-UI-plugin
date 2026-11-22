package com.myares.olympus.snowwar;

import com.eu.habbo.messages.incoming.MessageHandler;
import com.myares.olympus.snowwar.gamecenter.GameCenterJoinGameEvent;
import com.myares.olympus.snowwar.incoming.SnowStormGetAllTimeLeaderboardEvent;
import com.myares.olympus.snowwar.incoming.SnowStormGetWeeklyFriendsLeaderboardEvent;
import com.myares.olympus.snowwar.incoming.SnowStormJoinQueueEvent;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class SnowWarPacketsTest {
    @Test
    public void everyHandlerIsRegisteredOnceAndCanBeInstantiated() throws Exception {
        Map<Integer, Class<? extends MessageHandler>> handlers = SnowWarPackets.handlers();
        Set<Class<?>> classes = new HashSet<>();

        for (Map.Entry<Integer, Class<? extends MessageHandler>> handler : handlers.entrySet()) {
            assertTrue(handler.getValue().getSimpleName() + " is registered twice", classes.add(handler.getValue()));
            // PacketManager creates one instance per packet through the public no-arg constructor.
            assertTrue(Modifier.isPublic(handler.getValue().getModifiers()));
            handler.getValue().getConstructor().newInstance();
        }

        assertEquals(27, handlers.size());
    }

    @Test
    public void headersAreTheOnesTheClientSends() {
        Map<Integer, Class<? extends MessageHandler>> handlers = SnowWarPackets.handlers();

        assertSame(GameCenterJoinGameEvent.class, handlers.get(1458));
        assertSame(SnowStormJoinQueueEvent.class, handlers.get(6012));
        assertSame(SnowStormGetAllTimeLeaderboardEvent.class, handlers.get(6027));
        assertSame(SnowStormGetWeeklyFriendsLeaderboardEvent.class, handlers.get(6030));
        // 6002 belongs to the client's furni click packet.
        assertNull(handlers.get(6002));
    }

    @Test
    public void noTwoHeadersOfTheSameDirectionShareAnId() throws Exception {
        Map<Integer, String> toClient = new HashMap<>();
        Map<Integer, String> toServer = new HashMap<>();

        for (Field field : SnowWarHeaders.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != int.class) continue;

            // Composer ids keep the emulator's CamelCase names, client packets are upper case.
            boolean composer = !field.getName().equals(field.getName().toUpperCase());
            String previous = (composer ? toClient : toServer).put(field.getInt(null), field.getName());
            assertNull(field.getName() + " reuses the id of " + previous, previous);
        }

        assertFalse(toClient.isEmpty());
        assertEquals(27, toServer.size());
    }
}
