package app.matumizi.core

/**
 * Whether the small taps the app gives (a payment arriving, the ring turning over) can reach the hand at all. Android
 * decides that, not the app, from a few things the phone reports. This turns them into one answer, so Settings can say
 * plainly why nothing is felt.
 *
 * It cannot see the strength slider that some phones add (Samsung's "Vibration intensity"), so [ON] means that nothing
 * the phone reports is in the way, not that a tap is certain to be felt.
 */
enum class TouchFeel {
    /** Nothing the phone reports is in the way. */
    ON,

    /** The phone's own touch-vibration switch is off, so Android drops every tap. */
    SWITCHED_OFF,

    /** Battery saver is on, and on many phones it turns touch vibration off while it is. */
    BATTERY_SAVER,

    /** The device has no vibration motor to feel anything with. */
    NO_MOTOR;

    companion object {
        /** The first thing in the way, if there is one. No motor beats everything, and the switch beats battery saver. */
        fun of(hasMotor: Boolean, switchOn: Boolean, batterySaver: Boolean): TouchFeel = when {
            !hasMotor -> NO_MOTOR
            !switchOn -> SWITCHED_OFF
            batterySaver -> BATTERY_SAVER
            else -> ON
        }
    }
}
