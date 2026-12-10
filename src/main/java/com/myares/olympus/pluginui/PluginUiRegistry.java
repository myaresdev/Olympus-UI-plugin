package com.myares.olympus.pluginui;

import com.eu.habbo.Emulator;
import com.eu.habbo.plugin.HabboPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The interfaces the loaded plugins declare. Read from the jars when a client first asks, and
 * again only when the set of loaded plugins has changed: the order in which the emulator enables
 * its plugins does not matter, and a plugin loaded at runtime is seen at the next login. A message
 * from a client module goes by the last reading: it comes after the request that sent the module.
 */
public final class PluginUiRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger(PluginUiRegistry.class);
    private static final Object LOCK = new Object();

    private static final class Snapshot {
        final Set<HabboPlugin> plugins;
        final Map<String, PluginUiModule> modules;

        Snapshot(Set<HabboPlugin> plugins, Map<String, PluginUiModule> modules) {
            this.plugins = plugins;
            this.modules = modules;
        }
    }

    private static volatile Snapshot snapshot;

    private PluginUiRegistry() {
    }

    static List<PluginUiModule> modules() {
        return new ArrayList<>(current().modules.values());
    }

    /* Null when no loaded plugin declares that interface. */
    static PluginUiModule find(String id) {
        Snapshot known = snapshot;

        if (known == null) {
            known = current();
        }

        return id == null ? null : known.modules.get(id);
    }

    private static Snapshot current() {
        synchronized (LOCK) {
            Set<HabboPlugin> loaded = Collections.newSetFromMap(new IdentityHashMap<>());
            loaded.addAll(Emulator.getPluginManager().getPlugins());

            Snapshot known = snapshot;

            if (known != null && known.plugins.equals(loaded)) {
                return known;
            }

            Snapshot scanned = new Snapshot(loaded, scan(loaded));
            snapshot = scanned;
            return scanned;
        }
    }

    private static Map<String, PluginUiModule> scan(Set<HabboPlugin> plugins) {
        List<PluginUiModule> found = new ArrayList<>();

        for (HabboPlugin plugin : plugins) {
            String name = plugin.configuration == null ? plugin.getClass().getName() : plugin.configuration.name;

            try {
                PluginUiModule module = PluginUiModule.load(name, plugin, jar(plugin.classLoader));

                if (module != null) {
                    found.add(module);
                }
            } catch (IOException | RuntimeException e) {
                // one plugin with a broken declaration does not take the others' interfaces away
                LOGGER.error("Olympus UI -> plugin interface of {} not loaded: {}", name, e.getMessage(), e);
            }
        }

        Map<String, PluginUiModule> modules = index(found);

        for (PluginUiModule module : modules.values()) {
            LOGGER.info("Olympus UI -> plugin interface {} from {}: {} file(s), client API {}{}", module.id, module.pluginName,
                    module.files.size(), module.api, module.listens() ? "" : ", shows only (no " + PluginUi.METHOD + ")");
        }

        return modules;
    }

    /* By id, in a stable order. Two plugins claiming one id: the first by plugin name keeps it. */
    static Map<String, PluginUiModule> index(List<PluginUiModule> found) {
        List<PluginUiModule> sorted = new ArrayList<>(found);
        sorted.sort((a, b) -> a.pluginName.compareTo(b.pluginName));

        Map<String, PluginUiModule> modules = new LinkedHashMap<>();

        for (PluginUiModule module : sorted) {
            PluginUiModule first = modules.get(module.id);

            if (first != null) {
                LOGGER.error("Olympus UI -> plugin interface {} of {} not loaded: {} already uses that id", module.id, module.pluginName, first.pluginName);
                continue;
            }

            modules.put(module.id, module);
        }

        return modules;
    }

    /* The plugin's own jar only: getResource would ask the emulator's class path first. */
    private static PluginUiModule.Source jar(URLClassLoader loader) {
        return name -> {
            URL url = loader == null ? null : loader.findResource(name);

            if (url == null) {
                return null;
            }

            // uncached: a cached jar would stay open, and locked on Windows, after the plugin is unloaded
            URLConnection connection = url.openConnection();
            connection.setUseCaches(false);
            return connection.getInputStream();
        };
    }
}
