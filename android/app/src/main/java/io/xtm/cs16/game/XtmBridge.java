package io.xtm.cs16.game;

/** JNI entry points implemented in engine/platform/android/xtm_bridge.c (see patches/). */
final class XtmBridge {
    static final int KEY_DEST_GAME = 1, KEY_DEST_MENU = 2;
    static final int CA_DISCONNECTED = 0, CA_CONNECTING = 1, CA_ACTIVE = 4;

    static native void nativeCommand(String command);
    static native void nativeKey(int key, boolean down);
    static native void nativeLook(float yawDegrees, float pitchDegrees);
    static native void nativeMove(float forward, float side);
    static native void nativeSetScopeScale(float scale);
    static native void nativeReleaseAll();
    static native int nativeStatus();
}
