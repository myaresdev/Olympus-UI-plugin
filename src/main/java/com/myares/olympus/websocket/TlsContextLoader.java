package com.myares.olympus.websocket;

import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

public final class TlsContextLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger(TlsContextLoader.class);

    private TlsContextLoader() {
    }

    /** {@code ssl/cert.pem} + {@code ssl/privkey.pem} next to the emulator; null means plain ws. */
    public static SslContext load(File directory) {
        File cert = new File(directory, "cert.pem");
        File key = new File(directory, "privkey.pem");

        if (!cert.isFile() || !key.isFile()) {
            LOGGER.info("Olympus UI -> no {} / {}, listeners run without TLS.", cert.getPath(), key.getPath());
            return null;
        }

        try {
            return SslContextBuilder.forServer(cert, key).build();
        } catch (Exception e) {
            LOGGER.error("Olympus UI -> TLS certificate rejected, listeners run without TLS.", e);
            return null;
        }
    }
}
