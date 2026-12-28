package com.qimian233.ztool.hook.modules.systemframework.input

import android.os.Parcel
import android.os.Parcelable
import android.view.MotionEvent
import java.lang.reflect.Method

// See docs/research/lenovo_keyboard_input_pipeline_audit.md.

/** Binder protocol constants and Parcel helpers for IME-less Lenovo Freewrite sessions. */
object FreewriteBridgeProtocol {

    const val DESCRIPTOR = "com.qimian233.ztool.freewrite.bridge.v1"
    const val ZUI_HANDWRITING_SERVICE_NAME = "zui_hand_writing"
    const val LENOVO_PEN_PACKAGE = "com.lenovo.penservice"
    const val LENOVO_HANDWRITING_IME_ID =
        "com.lenovo.penservice/com.lenovo.pen.handwriting.service.HandwritingIme"

    // PenService -> system_server (ZuiHandWritingService)
    const val TX_REGISTER_CLIENT = 0x5A544631
    const val TX_FINISH_SESSION = 0x5A544632

    // system_server -> PenService (oneway client callback Binder)
    const val CB_START_SESSION = 0x5A544331
    const val CB_UPDATE_CURSOR_ANCHOR = 0x5A544332
    const val CB_INPUT_CLOSED = 0x5A544333

    @Volatile
    private var inputChannelCreator: Parcelable.Creator<*>? = null

    @Volatile
    private var inputChannelDisposeMethod: Method? = null

    fun writeNullableParcelable(parcel: Parcel, value: Any?) {
        val parcelable = value as? Parcelable
        if (parcelable == null) {
            parcel.writeInt(0)
        } else {
            parcel.writeInt(1)
            parcelable.writeToParcel(parcel, 0)
        }
    }

    fun <T : Parcelable> readNullableParcelable(parcel: Parcel, creator: Parcelable.Creator<T>): T? {
        return if (parcel.readInt() != 0) creator.createFromParcel(parcel) else null
    }

    fun readNullableInputChannel(parcel: Parcel): Any? {
        if (parcel.readInt() == 0) return null
        val creator = inputChannelCreator ?: runCatching {
            val cls = Class.forName("android.view.InputChannel")
            cls.getField("CREATOR").get(null) as? Parcelable.Creator<*>
        }.getOrNull()?.also { inputChannelCreator = it }
        return creator?.createFromParcel(parcel)
    }

    fun disposeInputChannel(channel: Any?) {
        if (channel == null) return
        try {
            val dispose = inputChannelDisposeMethod ?: channel.javaClass
                .getMethod("dispose")
                .also { inputChannelDisposeMethod = it }
            dispose.invoke(channel)
        } catch (_: Throwable) {}
    }

    fun writeMotionEvents(parcel: Parcel, events: List<*>?) {
        if (events.isNullOrEmpty()) {
            parcel.writeInt(0)
            return
        }
        val motionEvents = ArrayList<MotionEvent>(events.size)
        for (item in events) {
            if (item is MotionEvent) {
                motionEvents.add(item)
            }
        }
        parcel.writeInt(motionEvents.size)
        for (event in motionEvents) {
            event.writeToParcel(parcel, 0)
        }
    }

    fun readMotionEvents(parcel: Parcel): List<MotionEvent> {
        val count = parcel.readInt().coerceIn(0, 2048)
        if (count == 0) return emptyList()
        val list = ArrayList<MotionEvent>(count)
        repeat(count) {
            list.add(MotionEvent.CREATOR.createFromParcel(parcel))
        }
        return list
    }
}
