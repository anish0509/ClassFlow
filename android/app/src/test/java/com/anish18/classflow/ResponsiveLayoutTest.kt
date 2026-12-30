package com.anish18.classflow

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anish18.classflow.core.designsystem.layout.WindowWidthTier
import com.anish18.classflow.core.designsystem.layout.computeClassFlowLayoutSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponsiveLayoutTest {
    @Test
    fun `small phones tighten padding orb size and menu margins`() {
        val spec = computeClassFlowLayoutSpec(widthDp = 320.dp, heightDp = 640.dp)
        assertEquals(WindowWidthTier.Small, spec.widthTier)
        assertTrue(spec.isSmallWidth)
        assertFalse(spec.isTabletOrFoldable)
        assertEquals(12.dp, spec.horizontalPadding)
        assertEquals(54.dp, spec.actionOrbSize)
        assertEquals(1, spec.courseGridColumns)
        assertEquals(Dp.Unspecified, spec.dialogMaxWidth)
    }

    @Test
    fun `standard phones preserve compact baseline`() {
        val spec = computeClassFlowLayoutSpec(widthDp = 412.dp, heightDp = 915.dp)
        assertEquals(WindowWidthTier.Compact, spec.widthTier)
        assertEquals(16.dp, spec.horizontalPadding)
        assertEquals(62.dp, spec.actionOrbSize)
        assertEquals(1, spec.courseGridColumns)
        assertEquals(Dp.Unspecified, spec.contentMaxWidth)
    }

    @Test
    fun `portrait tablets and foldables enable two column grid and centered sheets`() {
        val spec = computeClassFlowLayoutSpec(widthDp = 720.dp, heightDp = 1024.dp)
        assertEquals(WindowWidthTier.Medium, spec.widthTier)
        assertTrue(spec.isTabletOrFoldable)
        assertEquals(2, spec.courseGridColumns)
        assertEquals(580.dp, spec.dialogMaxWidth)
        assertEquals(720.dp, spec.contentMaxWidth)
        assertEquals(500.dp, spec.bottomBarMaxWidth)
    }

    @Test
    fun `large landscape tablets expand to three course columns and cap width`() {
        val spec = computeClassFlowLayoutSpec(widthDp = 1280.dp, heightDp = 800.dp)
        assertEquals(WindowWidthTier.Expanded, spec.widthTier)
        assertEquals(3, spec.courseGridColumns)
        assertEquals(620.dp, spec.dialogMaxWidth)
        assertEquals(840.dp, spec.contentMaxWidth)
        assertEquals(54.dp, spec.timeAxisWidth)
    }

    @Test
    fun `short landscape split screen lowers minimum sheet height`() {
        val spec = computeClassFlowLayoutSpec(widthDp = 480.dp, heightDp = 420.dp)
        assertTrue(spec.isCompactHeight)
        assertEquals(180.dp, spec.minSheetAvailableHeight)
    }
}
