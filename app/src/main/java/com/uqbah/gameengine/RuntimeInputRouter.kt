package com.uqbah.gameengine

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/**
 * Normalizes Android keyboard, mouse, gamepad and touch events for a future
 * compatibility-runtime input adapter. Events are deliberately not consumed
 * by the launcher, so Android navigation and Compose controls keep working.
 */
internal object RuntimeInputRouter {
    enum class Kind { KEY, POINTER, GAMEPAD_AXIS, TOUCH }

    data class Packet(
        val kind: Kind,
        val deviceId: Int,
        val deviceName: String,
        val eventTime: Long,
        val code: Int = 0,
        val action: Int = 0,
        val x: Float = 0f,
        val y: Float = 0f,
        val axisX: Float = 0f,
        val axisY: Float = 0f,
        val axisZ: Float = 0f,
        val axisRz: Float = 0f,
        val pressure: Float = 0f
    )

    private const val CAPACITY = 256
    private val queue = ConcurrentLinkedQueue<Packet>()
    private val count = AtomicInteger(0)

    fun offerKey(event: KeyEvent) {
        if (event.action != KeyEvent.ACTION_DOWN && event.action != KeyEvent.ACTION_UP) return
        enqueue(Packet(
            kind = Kind.KEY,
            deviceId = event.deviceId,
            deviceName = InputDevice.getDevice(event.deviceId)?.name ?: "Keyboard",
            eventTime = event.eventTime,
            code = event.keyCode,
            action = event.action,
            pressure = if (event.isCanceled) 0f else 1f
        ))
    }

    fun offerMotion(event: MotionEvent) {
        val source = event.source
        val isGamepad = (source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        val isPointer = (source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
            (source and InputDevice.SOURCE_STYLUS) == InputDevice.SOURCE_STYLUS
        if (!isGamepad && !isPointer) return

        enqueue(Packet(
            kind = if (isGamepad) Kind.GAMEPAD_AXIS else Kind.POINTER,
            deviceId = event.deviceId,
            deviceName = event.device?.name ?: "Input device",
            eventTime = event.eventTime,
            code = event.action,
            action = event.actionButton,
            x = event.x,
            y = event.y,
            axisX = event.getAxisValue(MotionEvent.AXIS_X),
            axisY = event.getAxisValue(MotionEvent.AXIS_Y),
            axisZ = event.getAxisValue(MotionEvent.AXIS_Z),
            axisRz = event.getAxisValue(MotionEvent.AXIS_RZ),
            pressure = event.pressure
        ))
    }

    /** Called by a UQBA on-screen control surface when one is attached. */
    fun offerTouch(pointerId: Int, action: Int, normalizedX: Float, normalizedY: Float) {
        enqueue(Packet(
            kind = Kind.TOUCH,
            deviceId = -1,
            deviceName = "UQBA Touch",
            eventTime = System.nanoTime() / 1_000_000L,
            code = pointerId,
            action = action,
            x = normalizedX.coerceIn(0f, 1f),
            y = normalizedY.coerceIn(0f, 1f)
        ))
    }

    fun poll(): Packet? {
        val packet = queue.poll() ?: return null
        count.decrementAndGet()
        return packet
    }

    fun drain(maxPackets: Int = CAPACITY): List<Packet> {
        val result = ArrayList<Packet>(maxPackets.coerceIn(0, CAPACITY))
        repeat(maxPackets.coerceIn(0, CAPACITY)) {
            poll()?.let(result::add) ?: return@repeat
        }
        return result
    }

    fun pendingCount(): Int = count.get()

    private fun enqueue(packet: Packet) {
        while (count.get() >= CAPACITY) {
            if (queue.poll() != null) count.decrementAndGet() else break
        }
        queue.offer(packet)
        count.incrementAndGet()
    }
}
