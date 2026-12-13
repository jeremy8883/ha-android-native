package io.homeassistant.companion.android.dashboard.action

/**
 * What a control shows while the user sets it, and until the server answers. While a finger is down, the value
 * under it wins over everything. After that, the value sent is held until the server confirms it, reports another
 * value, or the action fails; no timer is involved.
 *
 * Controls that send while dragging (the colour wheel, colour temperature) get their earlier values back late: a
 * server value the drag passed through doesn't end the hold, so the control doesn't jump back to it.
 *
 * @property dragged the value under the finger, while dragging
 * @property sent the value set last, until the server answers
 * @property passed the values passed through since the hold began, whose late echoes don't end it
 */
data class HeldInput<T : Any>(val dragged: T? = null, val sent: T? = null, val passed: Set<T> = emptySet()) {
    /** Whether a finger is on the control. */
    val dragging: Boolean get() = dragged != null

    /** What the control shows, given the [server]'s value. */
    fun shown(server: T?): T? = dragged ?: sent ?: server

    /** The finger moved to [to]. */
    fun moved(to: T): HeldInput<T> = copy(dragged = to, passed = passed + setOfNotNull(sent, to))

    /** The finger was lifted: the value under it is now the one sent. */
    fun released(): HeldInput<T> = dragged?.let { HeldInput(sent = it, passed = passed) } ?: this

    /** The drag was cancelled: the control shows what it showed before. */
    fun cancelled(): HeldInput<T> = copy(dragged = null)

    /** The user set [to] directly (a tap, a button, accessibility). */
    fun set(to: T): HeldInput<T> = HeldInput(sent = to, passed = passed + setOfNotNull(sent))

    /**
     * The server reported [server]. A drag ignores it. Otherwise the hold ends when [server] is the value sent (as
     * [same] compares them, allowing for rounding) or one the drag didn't pass through, such as a clamped value.
     */
    fun serverChanged(server: T?, same: (T, T) -> Boolean): HeldInput<T> {
        val sent = sent
        return when {
            dragging -> this
            sent == null -> HeldInput()
            server != null && same(server, sent) -> HeldInput()
            server != null && passed.any { same(server, it) } -> this
            else -> HeldInput()
        }
    }

    /** An action failed: stop holding what was sent, so that the server's value shows. A drag goes on. */
    fun failed(): HeldInput<T> = if (dragging) copy(sent = null) else HeldInput()
}
