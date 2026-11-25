package com.myares.olympus.footprint;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FootprintLedgerTest {
    /* A 5 x 2 car at 45 degrees: three diagonals of 3, 4 and 4 tiles around the origin. */
    private static final int[] DIAGONAL = {
            -1, 1, 0, 0, 1, -1,
            -1, 2, 0, 1, 1, 0, 2, -1,
            -2, 1, -1, 0, 0, -1, 1, -2
    };

    private static final class Furni {
        boolean present = true;
        int x;
        int y;
        int rotation;

        Furni(int x, int y, int rotation) {
            this.x = x;
            this.y = y;
            this.rotation = rotation;
        }
    }

    /* Diagonal rotations declare DIAGONAL, the others leave the 2 x 5 rectangle to the emulator. */
    private static final FootprintLedger.Probe<Furni> PROBE = new FootprintLedger.Probe<Furni>() {
        @Override
        public boolean present(Furni furni) {
            return furni.present;
        }

        @Override
        public int x(Furni furni) {
            return furni.x;
        }

        @Override
        public int y(Furni furni) {
            return furni.y;
        }

        @Override
        public int rotation(Furni furni) {
            return furni.rotation;
        }

        @Override
        public int[] offsets(Furni furni, int rotation) {
            return rotation % 2 == 1 ? DIAGONAL.clone() : null;
        }

        @Override
        public void stockTiles(Furni furni, Set<Long> into) {
            boolean turned = furni.rotation == 2 || furni.rotation == 6;
            FootprintShape.rectangle(furni.x, furni.y, turned ? 5 : 2, turned ? 2 : 5, into);
        }
    };

    private FootprintLedger<Furni> ledger;

    @Before
    public void setUp() {
        this.ledger = new FootprintLedger<>(PROBE);
    }

    private static Set<Long> tiles(int[] offsets, int x, int y) {
        Set<Long> tiles = new HashSet<>();
        FootprintShape.tiles(offsets, x, y, tiles);
        return tiles;
    }

    private static Set<Long> rectangle(int x, int y, int width, int length) {
        Set<Long> tiles = new HashSet<>();
        FootprintShape.rectangle(x, y, width, length, tiles);
        return tiles;
    }

    @Test
    public void aDiagonalFootprintHasElevenTiles() {
        assertEquals(11, tiles(DIAGONAL, 10, 10).size());
    }

    /* The emulator's rectangle test puts a diagonal car on x 10..11, y 10..14: half of that is wrong. */
    @Test
    public void correctRemovesTheFurniFromATileOfTheRectangleItDoesNotCover() {
        Furni car = new Furni(10, 10, 1);
        this.ledger.track(car);

        List<Furni> found = new ArrayList<>(Collections.singletonList(car));
        this.ledger.correct(found, 11, 13);

        assertTrue(found.isEmpty());
    }

    @Test
    public void correctAddsTheFurniToACoveredTileOutsideTheRectangle() {
        Furni car = new Furni(10, 10, 1);
        this.ledger.track(car);

        Set<Furni> found = new HashSet<>();
        this.ledger.correct(found, 8, 11);

        assertEquals(Collections.singleton(car), found);
    }

    @Test
    public void correctKeepsWhatElseStandsOnTheTile() {
        Furni car = new Furni(10, 10, 1);
        Furni rug = new Furni(11, 13, 0);
        this.ledger.track(car);

        Set<Furni> found = new HashSet<>();
        found.add(car);
        found.add(rug);
        this.ledger.correct(found, 11, 13);

        assertEquals(Collections.singleton(rug), found);
    }

    /* A straight rotation declares nothing: the emulator's answer stands, whatever it is. */
    @Test
    public void correctLeavesAStraightFurniToTheEmulator() {
        Furni car = new Furni(10, 10, 2);
        this.ledger.track(car);

        Set<Furni> with = new HashSet<>(Collections.singleton(car));
        Set<Furni> without = new HashSet<>();
        this.ledger.correct(with, 12, 11);
        this.ledger.correct(without, 30, 30);

        assertEquals(Collections.singleton(car), with);
        assertTrue(without.isEmpty());
    }

    /* Tracked from FurniturePlacedEvent, with the coordinates of wherever it last stood. */
    @Test
    public void correctIgnoresAFurniThatIsNotInTheRoomYet() {
        Furni car = new Furni(10, 10, 1);
        car.present = false;
        this.ledger.track(car);

        Set<Furni> found = new HashSet<>();
        this.ledger.correct(found, 10, 10);

        assertTrue(found.isEmpty());
    }

    /* A room loads with the cache off: the states of the rectangle and of the footprint are both to redo. */
    @Test
    public void theFirstSightingOfADiagonalFurniRefreshesItsFootprintAndTheRectangle() {
        this.ledger.track(new Furni(10, 10, 1));

        Set<Long> expected = tiles(DIAGONAL, 10, 10);
        expected.addAll(rectangle(10, 10, 2, 5));

        assertEquals(expected, this.ledger.reconcile());
    }

    @Test
    public void aFurniThatStaysPutRefreshesNothing() {
        this.ledger.track(new Furni(10, 10, 1));
        this.ledger.reconcile();

        assertTrue(this.ledger.reconcile().isEmpty());
    }

    @Test
    public void aStraightFurniRefreshesNothingEvenWhenItMoves() {
        Furni car = new Furni(10, 10, 0);
        this.ledger.track(car);

        assertTrue(this.ledger.reconcile().isEmpty());

        car.x = 20;
        car.rotation = 2;

        assertTrue(this.ledger.reconcile().isEmpty());
    }

    @Test
    public void aMovedDiagonalFurniRefreshesTheOldAndTheNewFootprint() {
        Furni car = new Furni(10, 10, 1);
        this.ledger.track(car);
        this.ledger.reconcile();

        car.x = 20;
        car.y = 6;

        Set<Long> expected = tiles(DIAGONAL, 10, 10);
        expected.addAll(tiles(DIAGONAL, 20, 6));
        expected.addAll(rectangle(20, 6, 2, 5));

        assertEquals(expected, this.ledger.reconcile());
    }

    @Test
    public void turningStraightRefreshesTheFootprintItLeaves() {
        Furni car = new Furni(10, 10, 3);
        this.ledger.track(car);
        this.ledger.reconcile();

        car.rotation = 2;

        Set<Long> expected = tiles(DIAGONAL, 10, 10);
        expected.addAll(rectangle(10, 10, 5, 2));

        assertEquals(expected, this.ledger.reconcile());
        assertTrue(this.ledger.reconcile().isEmpty());
    }

    /* Room.pickUpItem refreshes its rectangle only. */
    @Test
    public void aPickedUpDiagonalFurniRefreshesItsFootprintOnceAndIsForgotten() {
        Furni car = new Furni(10, 10, 1);
        this.ledger.track(car);
        this.ledger.reconcile();

        car.present = false;

        assertEquals(tiles(DIAGONAL, 10, 10), this.ledger.reconcile());
        assertTrue(this.ledger.tracks(car));
        assertTrue(this.ledger.reconcile().isEmpty());
        assertFalse(this.ledger.tracks(car));
        assertTrue(this.ledger.isEmpty());
    }

    /* The room cycle may run between FurniturePlacedEvent and the furni joining the room. */
    @Test
    public void aFurniBeingPlacedSurvivesOneCycleOutsideTheRoom() {
        Furni car = new Furni(0, 0, 0);
        car.present = false;
        this.ledger.track(car);

        assertTrue(this.ledger.reconcile().isEmpty());

        car.present = true;
        car.x = 10;
        car.y = 10;
        car.rotation = 7;

        Set<Long> expected = tiles(DIAGONAL, 10, 10);
        expected.addAll(rectangle(10, 10, 2, 5));

        assertEquals(expected, this.ledger.reconcile());
        assertTrue(this.ledger.tracks(car));
    }

    @Test
    public void trackingTwiceKeepsTheFirstSighting() {
        Furni car = new Furni(10, 10, 1);
        this.ledger.track(car);
        this.ledger.reconcile();
        this.ledger.track(car);

        assertEquals(1, this.ledger.size());
        assertTrue(this.ledger.reconcile().isEmpty());
    }
}
