package com.myares.olympus.badges;

import com.myares.olympus.custombadges.CustomBadgeException;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class BadgeAdminTest {
    private static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0xFFFF0000);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static List<String> codes(BadgeAdmin.Page page) {
        List<String> codes = new ArrayList<>();
        for (BadgeAdmin.Entry entry : page.entries) codes.add(entry.badgeCode);
        return codes;
    }

    private static BadgeAdmin.Page page(List<String> codes, Map<String, Integer> owners, Map<String, String> manual, String query, String filter, int page) {
        return BadgeAdmin.page(codes, owners, manual, count -> count <= 1 ? "unique" : "common", query, filter, page);
    }

    @Test
    public void aBadgeCodeFitsTheUsersBadgesColumn() {
        assertTrue(BadgeAdmin.isValidCode("ACH_BasicClub1"));
        assertTrue(BadgeAdmin.isValidCode("A"));
        assertTrue(BadgeAdmin.isValidCode("ABCDEFGHIJKLMNOPQRSTUVWXYZ012345"));

        assertFalse(BadgeAdmin.isValidCode("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456"));
        assertFalse(BadgeAdmin.isValidCode(""));
        assertFalse(BadgeAdmin.isValidCode(null));
        assertFalse(BadgeAdmin.isValidCode("../etc"));
        assertFalse(BadgeAdmin.isValidCode("with space"));
        assertFalse(BadgeAdmin.isValidCode("CUSTAB12C-1"));
    }

    @Test
    public void onlyTheLeaderboardTiersAreRarities() {
        for (String rarity : BadgeLeaderboard.RARITIES) assertTrue(rarity, BadgeAdmin.isRarity(rarity));

        assertFalse(BadgeAdmin.isRarity("uncommon"));
        assertFalse(BadgeAdmin.isRarity(""));
        assertFalse(BadgeAdmin.isRarity(null));
    }

    @Test
    public void aPageCarriesOwnersTheAutomaticRarityAndTheManualOne() {
        Map<String, Integer> owners = new HashMap<>();
        owners.put("ADM", 1);
        owners.put("VIP", 7);
        Map<String, String> manual = Collections.singletonMap("VIP", "legendary");

        BadgeAdmin.Page page = page(Arrays.asList("ADM", "NEW", "VIP"), owners, manual, "", "", 0);

        assertEquals(3, page.total);
        assertEquals(1, page.pages);
        assertEquals(Arrays.asList("ADM", "NEW", "VIP"), codes(page));

        assertEquals("unique", page.entries.get(0).autoRarity);
        assertEquals("", page.entries.get(0).manualRarity);

        assertEquals(0, page.entries.get(1).ownerCount);
        assertEquals("", page.entries.get(1).autoRarity);

        assertEquals(7, page.entries.get(2).ownerCount);
        assertEquals("common", page.entries.get(2).autoRarity);
        assertEquals("legendary", page.entries.get(2).manualRarity);
    }

    @Test
    public void theSearchIgnoresCaseAndTheFiltersKeepManualOrOwnedBadges() {
        List<String> all = Arrays.asList("ACH_Login1", "ACH_Login2", "ADM", "VIP");
        Map<String, Integer> owners = Collections.singletonMap("ADM", 2);
        Map<String, String> manual = Collections.singletonMap("ACH_Login2", "epic");

        assertEquals(Arrays.asList("ACH_Login1", "ACH_Login2"), codes(page(all, owners, manual, "  login ", "", 0)));
        assertEquals("login", page(all, owners, manual, "  login ", "", 0).query);
        assertEquals(Arrays.asList("ACH_Login2"), codes(page(all, owners, manual, "", BadgeAdmin.FILTER_MANUAL, 0)));
        assertEquals(Arrays.asList("ADM"), codes(page(all, owners, manual, "", BadgeAdmin.FILTER_OWNED, 0)));
        assertEquals(Collections.emptyList(), codes(page(all, owners, manual, "login", BadgeAdmin.FILTER_OWNED, 0)));

        BadgeAdmin.Page unknownFilter = page(all, owners, manual, "", "whatever", 0);
        assertEquals(BadgeAdmin.FILTER_ALL, unknownFilter.filter);
        assertEquals(4, unknownFilter.total);
    }

    @Test
    public void pagesAreCutAtThePageSizeAndTheIndexIsClamped() {
        List<String> all = new ArrayList<>();
        for (int i = 0; i < BadgeAdmin.PAGE_SIZE * 2 + 5; i++) all.add(String.format("B%04d", i));

        BadgeAdmin.Page first = page(all, Collections.emptyMap(), Collections.emptyMap(), "", "", 0);
        assertEquals(3, first.pages);
        assertEquals(BadgeAdmin.PAGE_SIZE, first.entries.size());
        assertEquals("B0000", first.entries.get(0).badgeCode);

        BadgeAdmin.Page last = page(all, Collections.emptyMap(), Collections.emptyMap(), "", "", 99);
        assertEquals(2, last.page);
        assertEquals(5, last.entries.size());
        assertEquals("B0120", last.entries.get(0).badgeCode);

        assertEquals(0, page(all, Collections.emptyMap(), Collections.emptyMap(), "", "", -4).page);

        BadgeAdmin.Page none = page(all, Collections.emptyMap(), Collections.emptyMap(), "zzz", "", 3);
        assertEquals(1, none.pages);
        assertEquals(0, none.page);
        assertEquals(0, none.entries.size());
    }

    @Test
    public void codesWithoutAFileJoinTheListInOrder() {
        List<String> files = Arrays.asList("ADM", "VIP");
        Set<String> fileCodes = new HashSet<>(files);

        assertSame(files, BadgeAdmin.mergeCodes(files, fileCodes, new HashSet<>(Arrays.asList("ADM"))));
        assertEquals(Arrays.asList("ADM", "bot", "VIP"), BadgeAdmin.mergeCodes(files, fileCodes, new HashSet<>(Arrays.asList("VIP", "bot"))));
    }

    @Test
    public void theBadgeFolderIsListedByGifNameOnly() throws Exception {
        Path root = Files.createTempDirectory("olympus-badge-admin");
        Files.write(root.resolve("VIP.gif"), new byte[] {1});
        Files.write(root.resolve("adm.gif"), new byte[] {1});
        Files.write(root.resolve("ACH_Login1.gif"), new byte[] {1});
        Files.write(root.resolve("notes.txt"), new byte[] {1});

        assertEquals(Arrays.asList("ACH_Login1", "adm", "VIP"), BadgeAdmin.listCodes(root));
    }

    @Test
    public void anUploadWritesTheGifAndRefusesABadCodeATakenOneOrAWrongImage() throws Exception {
        Path root = Files.createTempDirectory("olympus-badge-upload");
        Set<String> taken = new HashSet<>(Arrays.asList("adm"));

        assertEquals("EVT_2026", BadgeAdmin.store(root.toString(), taken, " EVT_2026 ", png(40, 40)));
        assertEquals(40, ImageIO.read(root.resolve("EVT_2026.gif").toFile()).getWidth());

        assertRefused(root, taken, "EVT_2026", png(40, 40), "code_taken");
        assertRefused(root, taken, "ADM", png(40, 40), "code_taken");
        assertRefused(root, taken, "bad code", png(40, 40), "invalid_code");
        assertRefused(root, taken, "../EVT", png(40, 40), "invalid_code");
        assertRefused(root, taken, "EVT_BIG", png(50, 50), "wrong_dimensions");
        assertRefused(root, taken, "EVT_GIF", "GIF89a....".getBytes(), "invalid_image");
        assertFalse(Files.exists(root.resolve("EVT_BIG.gif")));
    }

    @Test
    public void anUploadNeedsAFolderThatExistsOnTheHost() throws IOException {
        Path root = Files.createTempDirectory("olympus-badge-folder");
        Path file = Files.createFile(root.resolve("ADM.gif"));

        assertTrue(BadgeAdmin.isUsableDirectory(root.toString()));

        assertFalse(BadgeAdmin.isUsableDirectory(""));
        assertFalse(BadgeAdmin.isUsableDirectory(null));
        assertFalse(BadgeAdmin.isUsableDirectory(file.toString()));
        assertFalse(BadgeAdmin.isUsableDirectory(root.resolve("missing").toString()));
        assertFalse(Files.exists(root.resolve("missing")));
    }

    @Test
    public void aManualRarityMapsOntoTheDisplayFurniScale() {
        assertEquals(BadgeInfo.RARITY_UNIQUE, BadgeInfo.rarityId("unique"));
        assertEquals(BadgeInfo.RARITY_LEGENDARY, BadgeInfo.rarityId("mythical"));
        assertEquals(BadgeInfo.RARITY_LEGENDARY, BadgeInfo.rarityId("legendary"));
        assertEquals(BadgeInfo.RARITY_EPIC, BadgeInfo.rarityId("epic"));
        assertEquals(BadgeInfo.RARITY_RARE, BadgeInfo.rarityId("rare"));
        assertEquals(BadgeInfo.RARITY_COMMON, BadgeInfo.rarityId("common"));
    }

    private static void assertRefused(Path root, Set<String> taken, String code, byte[] png, String expected) {
        try {
            BadgeAdmin.store(root.toString(), taken, code, png);
            fail("expected " + expected);
        } catch (CustomBadgeException e) {
            assertEquals(expected, e.getCode());
        }
    }
}
