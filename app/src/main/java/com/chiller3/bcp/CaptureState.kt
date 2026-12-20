package com.chiller3.bcp

import android.media.projection.MediaProjection

/**
 * Holds the active [MediaProjection] while live audio capture is turned on.
 *
 * [CaptureService] sets this when the user grants capture permission and clears it when capture
 * stops. [PlayerThread] reads it at the start of each call: if it is non-null, the phone's
 * internal audio is sent to the call instead of the selected audio file.
 */
object CaptureState {
    @Volatile
    var projection: MediaProjection? = null
}
