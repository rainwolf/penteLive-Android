package be.submanifold.pentelive;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.net.Uri;

import be.submanifold.pentelive.billing.BillingManager;
import be.submanifold.pentelive.net.SharedCookies;
import be.submanifold.pentelive.net.WebkitCookieStorage;

/**
 * Created by waliedothman on 14/05/16.
 */
public class MyApplication extends Application {

    private static Context mContext;
    private static boolean shouldQuit = false;
    private static BillingManager billingManager;

    @Override
    public void onCreate() {
        super.onCreate();
        mContext = this;
        // One cookie store for HttpURLConnection, OkHttp and WebView, before any Activity or Service runs.
        SharedCookies.install(new WebkitCookieStorage());
        ensureChannels(this);
    }

    /**
     * Creates the three notification channels. Re-creating an existing channel ID only updates
     * its name, so users' per-channel settings survive the rename.
     */
    public static void ensureChannels(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        AudioAttributes att = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        createChannel(c, nm, NotificationRouting.CH_TURN, R.string.channel_turn, R.raw.pentelivenotificationsound, att);
        createChannel(c, nm, NotificationRouting.CH_MESSAGES, R.string.channel_messages, R.raw.pentelivenotificationsound, att);
        createChannel(c, nm, NotificationRouting.CH_LIVE, R.string.channel_live, R.raw.newplayersound, att);
    }

    private static void createChannel(Context c, NotificationManager nm, String id, int nameRes, int soundRes, AudioAttributes att) {
        NotificationChannel channel = new NotificationChannel(id, c.getString(nameRes), NotificationManager.IMPORTANCE_DEFAULT);
        channel.setSound(Uri.parse("android.resource://" + c.getPackageName() + "/" + soundRes), att);
        nm.createNotificationChannel(channel);
    }

    public static Context getContext() {
        return mContext;
    }

    /** The process's one Play Billing manager (spec 3.2), created on first use. Main thread only. */
    public static BillingManager billing() {
        if (billingManager == null) {
            billingManager = new BillingManager(mContext);
        }
        return billingManager;
    }

    public static boolean isActivityVisible() {
        return activityVisible;
    }

    public static void activityResumed(Context ctx) {
        // Notifications are no longer cleared on every resume: home clears all, a board clears
        // its own game's notification, anything else leaves them for the user.
        activityVisible = true;
    }

    public static void activityPaused() {
        activityVisible = false;
    }

    private static boolean activityVisible;

    /** Game ID of the BoardActivity currently on screen, or null. */
    private static volatile String visibleGameId;

    /**
     * Same-process count of live MainActivity instances (a re-login can briefly stack a second
     * one), so isMainAlive() is false after process death and stays true until the last goes.
     */
    private static final java.util.concurrent.atomic.AtomicInteger mainAlive = new java.util.concurrent.atomic.AtomicInteger();

    public static void setVisibleGameId(String id) {
        visibleGameId = id;
    }

    public static String visibleGameId() {
        return visibleGameId;
    }

    /** MainActivity calls this with true from onCreate and false from onDestroy. */
    public static void setMainAlive(boolean alive) {
        if (alive) {
            mainAlive.incrementAndGet();
        } else if (mainAlive.decrementAndGet() < 0) {
            mainAlive.set(0);
        }
    }

    public static boolean isMainAlive() {
        return mainAlive.get() > 0;
    }

    public static boolean shouldQuit() {
        return shouldQuit;
    }

    public static void setShouldQuit(boolean shouldQuit) {
        MyApplication.shouldQuit = shouldQuit;
    }

}