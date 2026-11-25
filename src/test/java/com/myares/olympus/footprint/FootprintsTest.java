package com.myares.olympus.footprint;

import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class FootprintsTest {
    private static final int[] CROSS = {0, 0, 1, 0, -1, 0, 0, 1, 0, -1};

    public static class Declaring {
        public int[] olympusFootprint(int rotation) {
            return rotation % 2 == 1 ? CROSS : null;
        }
    }

    public static class Inheriting extends Declaring {
    }

    /* The interaction classes of a plugin need not be public. */
    static class Hidden {
        public int[] olympusFootprint(int rotation) {
            return CROSS;
        }
    }

    public static class Silent {
    }

    public static class WrongType {
        public List<Integer> olympusFootprint(int rotation) {
            return null;
        }
    }

    public static class WrongArgument {
        public int[] olympusFootprint(String rotation) {
            return CROSS;
        }
    }

    public static class Static {
        public static int[] olympusFootprint(int rotation) {
            return CROSS;
        }
    }

    public static class Throwing {
        public int[] olympusFootprint(int rotation) {
            throw new IllegalStateException("no room");
        }
    }

    public static class Odd {
        public int[] olympusFootprint(int rotation) {
            return new int[]{0, 0, 1};
        }
    }

    public static class Empty {
        public int[] olympusFootprint(int rotation) {
            return new int[0];
        }
    }

    @Test
    public void aDeclaredFootprintIsReadPerRotation() {
        assertTrue(Footprints.declares(Declaring.class));
        assertSame(CROSS, Footprints.declared(new Declaring(), 3));
        assertNull(Footprints.declared(new Declaring(), 2));
    }

    @Test
    public void theDeclarationIsInherited() {
        assertTrue(Footprints.declares(Inheriting.class));
        assertSame(CROSS, Footprints.declared(new Inheriting(), 1));
    }

    @Test
    public void aNonPublicClassCanDeclare() {
        assertTrue(Footprints.declares(Hidden.class));
        assertSame(CROSS, Footprints.declared(new Hidden(), 0));
    }

    @Test
    public void aFurniThatDeclaresNothingKeepsTheRectangle() {
        assertFalse(Footprints.declares(Silent.class));
        assertNull(Footprints.declared(new Silent(), 1));
        assertNull(Footprints.declared(null, 1));
        assertFalse(Footprints.declares(null));
    }

    @Test
    public void aMethodOfAnotherShapeIsNotADeclaration() {
        assertFalse(Footprints.declares(WrongType.class));
        assertFalse(Footprints.declares(WrongArgument.class));
        assertFalse(Footprints.declares(Static.class));
        assertNull(Footprints.declared(new WrongType(), 1));
    }

    /* The lookup runs inside Room.getItemsAt: a faulty furni must cost its own footprint, not the room. */
    @Test
    public void aFaultyDeclarationFallsBackToTheRectangle() {
        assertNull(Footprints.declared(new Throwing(), 1));
        assertNull(Footprints.declared(new Throwing(), 1));
        assertNull(Footprints.declared(new Odd(), 1));
        assertNull(Footprints.declared(new Empty(), 1));
    }

    @Test
    public void shapeArithmetic() {
        assertTrue(FootprintShape.covers(CROSS, 10, 20, 9, 20));
        assertTrue(FootprintShape.covers(CROSS, 10, 20, 10, 19));
        assertFalse(FootprintShape.covers(CROSS, 10, 20, 11, 21));

        Set<Long> tiles = new HashSet<>();
        FootprintShape.tiles(CROSS, 0, 0, tiles);
        assertEquals(5, tiles.size());

        /* an offset may lead off the map on the low side: the key keeps the sign */
        long key = FootprintShape.key(-1, -2);
        assertTrue(tiles.contains(FootprintShape.key(-1, 0)));
        assertEquals(-1, FootprintShape.x(key));
        assertEquals(-2, FootprintShape.y(key));
        assertEquals(7, FootprintShape.x(FootprintShape.key(7, -3)));
        assertEquals(-3, FootprintShape.y(FootprintShape.key(7, -3)));

        Set<Long> rectangle = new HashSet<>();
        FootprintShape.rectangle(4, 5, 2, 5, rectangle);
        assertEquals(10, rectangle.size());
        assertTrue(rectangle.contains(FootprintShape.key(5, 9)));
        assertFalse(rectangle.contains(FootprintShape.key(6, 5)));

        /* Room.getItemsAt counts a furni of size 0 as one tile */
        Set<Long> single = new HashSet<>();
        FootprintShape.rectangle(4, 5, 0, 0, single);
        assertEquals(new HashSet<>(Arrays.asList(FootprintShape.key(4, 5))), single);

        assertFalse(FootprintShape.valid(null));
        assertFalse(FootprintShape.valid(new int[0]));
        assertFalse(FootprintShape.valid(new int[]{1, 2, 3}));
        assertTrue(FootprintShape.valid(new int[]{0, 0}));
        assertArrayEquals(new int[]{0, 0, 1, 0, -1, 0, 0, 1, 0, -1}, CROSS);
    }

    /* Room.tileCache has this declaration; the hook depends on the JVM letting it be replaced. */
    public static class Holder {
        public final ConcurrentHashMap<String, String> tileCache = new ConcurrentHashMap<>();

        int size() {
            return this.tileCache.size();
        }
    }

    @Test
    public void aPublicFinalInstanceFieldCanBeReplaced() throws Exception {
        Holder holder = new Holder();
        ConcurrentHashMap<String, String> replacement = new ConcurrentHashMap<>();
        replacement.put("tile", "furni");

        Field field = Holder.class.getField("tileCache");
        FootprintHook.write(field, holder, replacement);

        assertSame(replacement, holder.tileCache);
        assertEquals(1, holder.size());
    }
}
