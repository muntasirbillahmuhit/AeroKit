package com.example.aerokit

import androidx.exifinterface.media.ExifInterface
import com.example.aerokit.ui.screens.calculateCenterCropBounds
import com.example.aerokit.ui.screens.calculateUprightDimensions
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageToolsHelperTest {

    @Test
    fun uprightDimensionsSwapForRotatedExifOrientations() {
        assertEquals(4000 to 3000, calculateUprightDimensions(4000, 3000, ExifInterface.ORIENTATION_NORMAL))
        assertEquals(4000 to 3000, calculateUprightDimensions(4000, 3000, ExifInterface.ORIENTATION_ROTATE_180))
        assertEquals(3000 to 4000, calculateUprightDimensions(4000, 3000, ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(3000 to 4000, calculateUprightDimensions(4000, 3000, ExifInterface.ORIENTATION_ROTATE_270))
        assertEquals(3000 to 4000, calculateUprightDimensions(4000, 3000, ExifInterface.ORIENTATION_TRANSPOSE))
        assertEquals(3000 to 4000, calculateUprightDimensions(4000, 3000, ExifInterface.ORIENTATION_TRANSVERSE))
    }

    @Test
    fun centerCropBoundsPreserveFullSourceResolution() {
        assertArrayEquals(intArrayOf(500, 0, 3000, 3000), calculateCenterCropBounds(4000, 3000, 1f))
        assertArrayEquals(intArrayOf(0, 375, 4000, 2250), calculateCenterCropBounds(4000, 3000, 16f / 9f))
    }
}
