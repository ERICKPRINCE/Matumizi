package app.matumizi.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TouchFeelTest {
    @Test
    fun nothingInTheWayMeansOn() {
        assertEquals(TouchFeel.ON, TouchFeel.of(hasMotor = true, switchOn = true, batterySaver = false))
    }

    @Test
    fun aMissingMotorBeatsEverythingElse() {
        assertEquals(TouchFeel.NO_MOTOR, TouchFeel.of(hasMotor = false, switchOn = true, batterySaver = false))
        assertEquals(TouchFeel.NO_MOTOR, TouchFeel.of(hasMotor = false, switchOn = false, batterySaver = true))
    }

    @Test
    fun theSwitchBeatsBatterySaver() {
        assertEquals(TouchFeel.SWITCHED_OFF, TouchFeel.of(hasMotor = true, switchOn = false, batterySaver = false))
        assertEquals(TouchFeel.SWITCHED_OFF, TouchFeel.of(hasMotor = true, switchOn = false, batterySaver = true))
    }

    @Test
    fun batterySaverAloneIsReportedOnItsOwn() {
        assertEquals(TouchFeel.BATTERY_SAVER, TouchFeel.of(hasMotor = true, switchOn = true, batterySaver = true))
    }
}
