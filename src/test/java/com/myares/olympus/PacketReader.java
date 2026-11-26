package com.myares.olympus;

import io.netty.buffer.ByteBuf;

import java.nio.charset.StandardCharsets;

/** Reads a composed packet the way the client does. */
public final class PacketReader {
    private PacketReader() {
    }

    public static String readString(ByteBuf buf) {
        byte[] data = new byte[buf.readShort()];
        buf.readBytes(data);
        return new String(data, StandardCharsets.UTF_8);
    }
}
