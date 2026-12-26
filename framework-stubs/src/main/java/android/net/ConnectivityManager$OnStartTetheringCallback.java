package android.net;

/**
 * The nested class of the real ConnectivityManager that hears whether tethering started. Android
 * marks it as a system API, so it is missing from the SDK but open to apps at run time.
 */
public abstract class ConnectivityManager$OnStartTetheringCallback {
    public void onTetheringStarted() {
    }

    public void onTetheringFailed() {
    }
}
