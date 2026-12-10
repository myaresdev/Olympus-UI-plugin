package com.myares.olympus.pluginui;

import com.eu.habbo.habbohotel.users.Habbo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** One plugin's interface, read out of its jar once: the files as the client gets them, and where its messages go. */
final class PluginUiModule {
    private static final Logger LOGGER = LoggerFactory.getLogger(PluginUiModule.class);

    /** Where a module's files come from: the plugin's own jar, or a map in a test. */
    interface Source {
        /* Null when there is no such file. */
        InputStream open(String name) throws IOException;
    }

    static final class File {
        final String name;
        final String contentType;
        final int bytes;
        final List<String> chunks;

        File(String name, String contentType, int bytes, List<String> chunks) {
            this.name = name;
            this.contentType = contentType;
            this.bytes = bytes;
            this.chunks = Collections.unmodifiableList(chunks);
        }
    }

    final String id;
    final int api;
    final String entry;
    final List<File> files;
    final String pluginName;

    private final Object target;
    private final Method receiver;
    private final AtomicBoolean deafReported = new AtomicBoolean();

    /* A plugin that fails on every message is logged this often, with the count of the failures in between. */
    private static final long FAILURE_LOG_INTERVAL_MS = 10000;
    private final AtomicLong failureLogged = new AtomicLong();
    private final AtomicLong failures = new AtomicLong();

    private PluginUiModule(PluginUiManifest manifest, List<File> files, String pluginName, Object target, Method receiver) {
        this.id = manifest.id;
        this.api = manifest.api;
        this.entry = manifest.entry;
        this.files = Collections.unmodifiableList(files);
        this.pluginName = pluginName;
        this.target = target;
        this.receiver = receiver;
    }

    /**
     * Null when the plugin declares no interface.
     *
     * @throws IllegalArgumentException with the reason, when what it declares cannot be served
     */
    static PluginUiModule load(String pluginName, Object target, Source source) throws IOException {
        byte[] manifestBytes = read(source, PluginUi.MANIFEST, PluginUi.MAX_FILE_BYTES);

        if (manifestBytes == null) {
            return null;
        }

        PluginUiManifest manifest = PluginUiManifest.parse(new String(manifestBytes, StandardCharsets.UTF_8));

        if (manifest == null) {
            return null;
        }

        List<File> files = new ArrayList<>();
        int total = 0;

        for (String name : manifest.files) {
            byte[] content = read(source, name, PluginUi.MAX_FILE_BYTES);

            if (content == null) {
                throw new IllegalArgumentException("\"" + name + "\" is declared but is not in the jar");
            }

            total += content.length;

            if (total > PluginUi.MAX_MODULE_BYTES) {
                throw new IllegalArgumentException("the declared files weigh more than " + PluginUi.MAX_MODULE_BYTES + " bytes together");
            }

            files.add(new File(name, PluginUiManifest.contentType(name), content.length, chunks(content)));
        }

        return new PluginUiModule(manifest, files, pluginName, target, receiver(target));
    }

    /* The file whole, null when it is missing. */
    private static byte[] read(Source source, String name, int limit) throws IOException {
        try (InputStream stream = source.open(name)) {
            if (stream == null) {
                return null;
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;

            while ((read = stream.read(buffer)) != -1) {
                out.write(buffer, 0, read);

                if (out.size() > limit) {
                    throw new IllegalArgumentException("\"" + name + "\" weighs more than " + limit + " bytes");
                }
            }

            return out.toByteArray();
        }
    }

    static List<String> chunks(byte[] content) {
        String encoded = Base64.getEncoder().encodeToString(content);
        List<String> chunks = new ArrayList<>();

        for (int start = 0; start < encoded.length(); start += PluginUi.CHUNK_CHARS) {
            chunks.add(encoded.substring(start, Math.min(encoded.length(), start + PluginUi.CHUNK_CHARS)));
        }

        return chunks;
    }

    /* A module that only shows things needs no receiver. */
    private static Method receiver(Object target) {
        if (target == null) {
            return null;
        }

        try {
            Method method = target.getClass().getMethod(PluginUi.METHOD, Habbo.class, String.class);
            return Modifier.isStatic(method.getModifiers()) ? null : method;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    boolean listens() {
        return receiver != null;
    }

    /** Hands a text from the client module to its plugin. A plugin that throws is logged, never the sender's problem. */
    void deliver(Habbo habbo, String text) {
        if (receiver == null) {
            if (deafReported.compareAndSet(false, true)) {
                LOGGER.warn("Olympus UI -> plugin interface {}: {} has no public {}(Habbo, String), its module's messages are dropped", id, pluginName, PluginUi.METHOD);
            }

            return;
        }

        try {
            receiver.invoke(target, habbo, text);
        } catch (InvocationTargetException e) {
            failed("failed on a message", e.getCause());
        } catch (IllegalAccessException | RuntimeException e) {
            failed("cannot be called", e);
        }
    }

    /* Every failure is counted and the log says how many: a client cannot fill it by repeating the message that fails. */
    private void failed(String what, Throwable error) {
        failures.incrementAndGet();

        long now = System.currentTimeMillis();
        long last = failureLogged.get();

        if ((last == 0 || now - last >= FAILURE_LOG_INTERVAL_MS) && failureLogged.compareAndSet(last, now)) {
            LOGGER.error("Olympus UI -> plugin interface {}: {} {} ({} time(s) since the last report)", id, pluginName, what, failures.getAndSet(0), error);
        }
    }
}
