package android.telephony.ims; // Modified 2026-12 for the LG V50 on LineageOS 24; see V50-CHANGES.md.

import android.os.Bundle;
import java.util.HashMap;

/** Compile-time stub for AOSP ImsConferenceState (not in public SDK). */
public class ImsConferenceState {
    public static final String USER = "user";
    public static final String ENDPOINT = "endpoint";
    public static final String STATUS = "status";
    public static final String STATUS_CONNECTED = "connected";
    public final HashMap<String, Bundle> mParticipants =
            new HashMap<String, Bundle>();
    public ImsConferenceState() {}
}
