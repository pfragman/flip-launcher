package com.pfragman.fliplauncher.ui;

import android.net.ConnectivityManager$OnStartTetheringCallback;

/** Java, because its parent only exists as a compile-time stub (see the framework-stubs module). */
final class HotspotStartCallback extends ConnectivityManager$OnStartTetheringCallback {
    private final Runnable onStarted;
    private final Runnable onFailed;

    HotspotStartCallback(Runnable onStarted, Runnable onFailed) {
        this.onStarted = onStarted;
        this.onFailed = onFailed;
    }

    @Override
    public void onTetheringStarted() {
        onStarted.run();
    }

    @Override
    public void onTetheringFailed() {
        onFailed.run();
    }
}
