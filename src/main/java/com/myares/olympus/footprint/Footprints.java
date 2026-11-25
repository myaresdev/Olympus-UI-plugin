package com.myares.olympus.footprint;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How a furni declares the tiles it occupies.
 *
 * Every plugin jar has its own class loader, so an interface defined here would
 * be invisible to the plugin that owns the furni. The contract is a method
 * instead, found by name on the interaction class:
 *
 * <pre>public int[] olympusFootprint(int rotation)</pre>
 *
 * It returns the occupied tiles as (dx, dy) pairs from the furni's origin tile,
 * or null when the stock width by length rectangle applies to that rotation.
 */
public final class Footprints {
    public static final String METHOD = "olympusFootprint";

    private static final Logger LOGGER = LoggerFactory.getLogger(Footprints.class);
    private static final MethodType SHAPE = MethodType.methodType(int[].class, Object.class, int.class);
    private static final Set<Class<?>> FAULTY = Collections.newSetFromMap(new ConcurrentHashMap<Class<?>, Boolean>());

    /* ClassValue drops the entry with the class, so a reloaded plugin leaves nothing behind. */
    private static final ClassValue<Declaration> DECLARATIONS = new ClassValue<Declaration>() {
        @Override
        protected Declaration computeValue(Class<?> type) {
            return new Declaration(resolve(type));
        }
    };

    private Footprints() {
    }

    public static boolean declares(Class<?> type) {
        return type != null && DECLARATIONS.get(type).handle != null;
    }

    /** The declared offsets for this rotation, or null when the stock rectangle applies. */
    public static int[] declared(Object furni, int rotation) {
        if (furni == null) {
            return null;
        }

        MethodHandle handle = DECLARATIONS.get(furni.getClass()).handle;
        if (handle == null) {
            return null;
        }

        try {
            int[] offsets = (int[]) handle.invokeExact(furni, rotation);
            if (offsets == null) {
                return null;
            }

            if (!FootprintShape.valid(offsets)) {
                complain(furni.getClass(), "returned " + offsets.length + " values, expected (dx, dy) pairs", null);
                return null;
            }

            return offsets;
        } catch (Throwable e) {
            complain(furni.getClass(), "threw", e);
            return null;
        }
    }

    private static MethodHandle resolve(Class<?> type) {
        try {
            Method method = type.getMethod(METHOD, int.class);
            if (Modifier.isStatic(method.getModifiers()) || method.getReturnType() != int[].class) {
                complain(type, "must be an instance method returning int[]", null);
                return null;
            }

            method.setAccessible(true);
            return MethodHandles.lookup().unreflect(method).asType(SHAPE);
        } catch (NoSuchMethodException e) {
            return null;
        } catch (Exception e) {
            complain(type, "cannot be reached", e);
            return null;
        }
    }

    /* Once per class: the lookup runs on every tile query. */
    private static void complain(Class<?> type, String problem, Throwable cause) {
        if (FAULTY.add(type)) {
            LOGGER.error("Olympus UI -> footprint: {}.{}(int) {}; the stock rectangle is used", type.getName(), METHOD, problem, cause);
        }
    }

    private static final class Declaration {
        final MethodHandle handle;

        Declaration(MethodHandle handle) {
            this.handle = handle;
        }
    }
}
