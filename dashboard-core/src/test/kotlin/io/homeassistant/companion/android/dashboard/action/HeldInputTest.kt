package io.homeassistant.companion.android.dashboard.action

import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class HeldInputTest {
    private val withinOne = { a: Double, b: Double -> abs(a - b) <= 1.0 }

    @Test
    fun `Given a drag when the server reports a value then the finger's value still shows`() {
        val hold = HeldInput<Double>().moved(40.0).moved(50.0).serverChanged(40.0, withinOne)

        assertEquals(50.0, hold.shown(40.0))
    }

    @Test
    fun `Given a released drag when the server has not answered then the value sent shows`() {
        val hold = HeldInput<Double>().moved(50.0).released()

        assertFalse(hold.dragging)
        assertEquals(50.0, hold.shown(10.0))
    }

    @Test
    fun `Given a released drag when a value it passed through comes back late then the value sent still shows`() {
        val hold = HeldInput<Double>().moved(20.0).moved(50.0).moved(80.0).released()
            .serverChanged(50.0, withinOne)

        assertEquals(80.0, hold.shown(50.0))
    }

    @Test
    fun `Given a released drag when the server confirms it with rounding then the server's value shows`() {
        val hold = HeldInput<Double>().moved(20.0).moved(80.0).released().serverChanged(79.6, withinOne)

        assertEquals(HeldInput<Double>(), hold)
        assertEquals(79.6, hold.shown(79.6))
    }

    @Test
    fun `Given a released drag when the server reports another value then the server's value shows`() {
        val hold = HeldInput<Double>().moved(20.0).moved(80.0).released().serverChanged(65.0, withinOne)

        assertEquals(65.0, hold.shown(65.0))
    }

    @Test
    fun `Given a value sent when the action fails then the server's value shows`() {
        val hold = HeldInput<Double>().set(80.0).failed()

        assertEquals(10.0, hold.shown(10.0))
    }

    @Test
    fun `Given a drag when an earlier action fails then the finger's value still shows`() {
        val hold = HeldInput<Double>().set(30.0).moved(60.0).failed()

        assertEquals(60.0, hold.shown(10.0))
        assertEquals(10.0, hold.cancelled().shown(10.0))
    }

    @Test
    fun `Given a value sent when a new drag ends then a late echo of the first value is ignored`() {
        val hold = HeldInput<Double>().set(30.0).moved(70.0).released().serverChanged(30.0, withinOne)

        assertEquals(70.0, hold.shown(30.0))
    }

    @Test
    fun `Given a cancelled drag then the value sent before it shows`() {
        val hold = HeldInput<Double>().set(30.0).moved(70.0).cancelled()

        assertEquals(30.0, hold.shown(10.0))
    }
}
