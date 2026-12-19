package dev.smartuse.android

import org.junit.Assert.*
import org.junit.Test

class PointerTest {
    @Test fun fastSwipesCoverMoreOfTheScreen() {
        val p = PointerMotion(2f)
        p.resize(1080, 2340)
        val start = p.point
        p.drag(20f, 0f, 80L)
        val slow = p.point.x - start.x
        p.place(start.x, start.y)
        p.drag(20f, 0f, 8L)
        assertTrue(p.point.x - start.x > slow)
        assertEquals(start.y, p.point.y)
    }

    @Test fun positionNeverLeavesDisplay() {
        val p = PointerMotion(1f)
        p.resize(800, 1200)
        p.drag(-5000f, 9000f, 0)
        assertEquals(PixelPoint(0f, 1199f), p.point)
        p.drag(Float.NaN, Float.POSITIVE_INFINITY, 3)
        assertEquals(PixelPoint(0f, 1199f), p.point)
    }

    @Test fun displayChangesPreserveRelativePosition() {
        val p = PointerMotion(1f)
        p.resize(600, 1300)
        p.place(150f, 650f)
        p.resize(1300, 600)
        assertEquals(PixelPoint(325f, 300f), p.point)
        p.nudge(PointerCommand.Move(0, 0))
        assertEquals(PixelPoint(650f, 300f), p.point)
    }

    @Test fun pointerCommandsInBothLanguages() {
        assertEquals(PointerCommand.Move(-30, 0), PointerCommand.parse("Move left 30"))
        assertEquals(PointerCommand.Move(-30, 0), PointerCommand.parse("왼쪽 30"))
        assertEquals(PointerCommand.Move(0, 48), PointerCommand.parse("아래로 이동"))
        assertEquals(PointerCommand.Move(0, -48), PointerCommand.parse("move up"))
        assertEquals(PointerCommand.Locate("검색"), PointerCommand.parse("검색으로 이동"))
        assertEquals(PointerCommand.Locate("Coffee"), PointerCommand.parse("Move to Coffee"))
        assertEquals(PointerCommand.Click, PointerCommand.parse("여기 클릭"))
        assertEquals(PointerCommand.Click, PointerCommand.parse("Click here!"))
    }

    @Test fun gesturesAreNotParsedFromOtherCommands() {
        listOf("Scroll down", "위로", "아래로", "tap Send", "type click", "click a link", "here").forEach {
            assertNull(it, PointerCommand.parse(it))
        }
        assertEquals(Op.DOWN, Commands.local("아래로", emptyList()).op)
    }
}
