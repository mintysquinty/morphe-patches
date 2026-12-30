package app.morphe.extension.twitter;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.os.Build;
import android.util.Log;

public final class PipHelper {
    private static final String TAG = "XPIP";

    public static void setForcedPipParams(Activity activity, PictureInPictureParams orig) {
        if (activity == null || Build.VERSION.SDK_INT < 26) return;
        try {
            PictureInPictureParams.Builder b = (orig != null)
                    ? new PictureInPictureParams.Builder(orig)
                    : new PictureInPictureParams.Builder();
            if (Build.VERSION.SDK_INT >= 31) {
                b.setAutoEnterEnabled(true);
            }
            activity.setPictureInPictureParams(b.build());
            Log.i(TAG, "setForcedPipParams (freeform) OK on " + activity.getClass().getName());
        } catch (Throwable t) {
            Log.w(TAG, "setForcedPipParams FAILED on " + activity.getClass().getName(), t);
        }
    }

    public static void applyAutoEnter(Object obj) {
        if (Build.VERSION.SDK_INT < 31 || !(obj instanceof Activity)) return;
        Activity activity = (Activity) obj;
        if (activity.isFinishing() || activity.isDestroyed() || activity.isInPictureInPictureMode()) {
            return;
        }
        try {
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAutoEnterEnabled(true)
                    .build();
            activity.setPictureInPictureParams(params);
            Log.i(TAG, "applyAutoEnter (freeform) OK on " + activity.getClass().getName());
        } catch (Throwable t) {
            Log.w(TAG, "applyAutoEnter FAILED on " + activity.getClass().getName(), t);
        }
    }

    public static void tryEnterPip(Object obj) {
        if (Build.VERSION.SDK_INT < 26 || !(obj instanceof Activity)) return;
        Activity activity = (Activity) obj;
        if (activity.isFinishing() || activity.isChangingConfigurations() || activity.isInPictureInPictureMode()) {
            return;
        }
        try {
            PictureInPictureParams.Builder b = new PictureInPictureParams.Builder();
            if (Build.VERSION.SDK_INT >= 31) {
                b.setAutoEnterEnabled(true);
            }
            boolean ok = activity.enterPictureInPictureMode(b.build());
            Log.i(TAG, "tryEnterPip (freeform)=" + ok + " on " + activity.getClass().getName());
        } catch (Throwable t) {
            Log.w(TAG, "tryEnterPip FAILED on " + activity.getClass().getName(), t);
        }
    }
}
