package com.myares.olympus.ui;

import org.junit.Test;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class AssetsFolderTest {
    @Test
    public void theAssetsFolderIsTheServedOneElseTheOneAroundTheBadgeFolder() {
        String served = new File("served-assets").getAbsolutePath().replace('\\', '/');

        assertEquals(served, AssetsFolder.current(" served-assets ", "/srv/hotel/nitro-assets/c_images/album1584"));
        assertEquals("/srv/hotel/nitro-assets", AssetsFolder.current("", "/srv/hotel/nitro-assets/c_images/album1584/"));
        assertEquals("C:/hotel/nitro-assets", AssetsFolder.current(null, "C:\\hotel\\nitro-assets\\c_images\\album1584"));
    }

    @Test
    public void aBadgeFolderOutsideTheStockLayoutNamesNoAssetsFolder() {
        assertNull(AssetsFolder.current("", "/srv/hotel/badges"));
        assertNull(AssetsFolder.current("", ""));
        assertNull(AssetsFolder.current(null, null));
    }
}
