package be.submanifold.pentelive;

/**
 * Created by waliedothman on 12/05/16.
 */

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Date;
import java.util.Map;

public class MyFcmListenerService extends FirebaseMessagingService {

    private static final String TAG = "MyFcmListenerService";
    private static final int REGISTRATION_TIMEOUT_MS = 60_000;
    private MediaPlayer mediaPlayer;


    @Override
    public void onNewToken(String newToken) {
        FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                return;
            }

            // Get new FCM registration token
            String refreshedToken = task.getResult();

            // TODO: Implement this method to send any registration to your app's servers.
            new SendRegistrationTask(refreshedToken).execute();
        }
        );
    }

    public class SendRegistrationTask extends BackgroundTask<Void, Boolean> {

        private final String token;

        SendRegistrationTask(String token) {
            this.token = token;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            String storedUserName = PrefUtils.getFromPrefs(MyFcmListenerService.this, PrefUtils.PREFS_LOGIN_USERNAME_KEY, null);
            String storedPassword = PrefUtils.getFromPrefs(MyFcmListenerService.this, PrefUtils.PREFS_LOGIN_PASSWORD_KEY, null);
            String storedToken = PrefUtils.getFromPrefs(MyFcmListenerService.this, PrefUtils.PREFS_TOKEN_KEY, "");

            Date date = new Date(System.currentTimeMillis()); //or simply new Date();
            long millisNow = date.getTime();
            if ((storedPassword != null && storedUserName != null) || !storedToken.equals(this.token)) {
                try {
                    PrefUtils.saveLongToPrefs(MyFcmListenerService.this, PrefUtils.PREFS_TOKENLASTSENT_KEY, 0);
                    URL url = new URL("https://www.pente.org/gameServer/notification?device=android&token=" + this.token);
                    if (PentePlayer.development) {
                        url = new URL("https://10.0.2.2/gameServer/notification?device=android&token=" + this.token);
                    }
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                    connection.setConnectTimeout(REGISTRATION_TIMEOUT_MS);
                    connection.setReadTimeout(REGISTRATION_TIMEOUT_MS);
                    int responseCode = connection.getResponseCode();
                    if (responseCode != 200) {
                        System.out.println("response code for submit was " + responseCode);
                    }

                    StringBuilder output = new StringBuilder();
                    BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                    System.out.println("output===============" + br);
                    String line = "";
                    while ((line = br.readLine()) != null) {
                        output.append(line + "\n");
                    }
                    br.close();

                    if (output.toString().contains("It seems to have worked")) {
                        PrefUtils.saveLongToPrefs(MyFcmListenerService.this, PrefUtils.PREFS_TOKENLASTSENT_KEY, millisNow);
                        PrefUtils.saveToPrefs(MyFcmListenerService.this, PrefUtils.PREFS_TOKEN_KEY, this.token);
                    }


                } catch (IOException e1) {
                    e1.printStackTrace();
                    return false;
                }
            }

            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {
        }

        @Override
        protected void onCancelled() {
        }
    }

    // [END refresh_token]

    @Override
    public void onMessageReceived(RemoteMessage message) {
        String from = message.getFrom();
        Map<String, String> data = message.getData();

        String messageStr = (String) data.get("message");
        Log.d(TAG, "kitty message: " + messageStr);
//        Log.d(TAG, "Message: " + messageStr);

        if (from.startsWith("/topics/")) {
            // message received from some topic.
        } else {
            // normal downstream message.
        }

        // [START_EXCLUDE]
        /**
         * Production applications would usually process the message here.
         * Eg: - Syncing with server.
         *     - Store message in local database.
         *     - Update UI.
         */

        /**
         * In some cases it may be useful to show a notification indicating to the user
         * that a message was received.
         */

//        Map<String, String> params = message.getData();
//        JSONObject object = new JSONObject(params);
//        System.out.println(object.toString());
        sendNotification(message);

        // [END_EXCLUDE]
    }
    // [END receive_message]

    /**
     * Shows a received push: a system notification (one per game / invitation / message, on its
     * own channel) unless it is a silent push or the move for the board on screen, plus the
     * in-app sound and broadcasts while the app is visible.
     *
     * @param message FCM message received.
     */
    private void sendNotification(RemoteMessage message) {
        Map<String, String> data = message.getData();
        String messageStr = data.get("message");
        NotificationRouting.Type t = NotificationRouting.classify(data);
        String key = NotificationRouting.key(t, data);
        boolean visible = MyApplication.isActivityVisible();

        if (t == NotificationRouting.Type.SILENT) {
            if (visible) {
                sendBroadcasts(t, data, null);
            }
            return;
        }

        String localMsgStr = bodyText(t, data, messageStr);
        boolean inAppSoundsOff = PrefUtils.getBooleanFromPrefs(MyApplication.getContext(), PrefUtils.PREFS_INAPPSOUNDSOFF_KEY, false);
        boolean post = NotificationRouting.shouldPostSystem(t, key, visible, MyApplication.visibleGameId());

        if (post) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.putExtra(NotificationRouting.EXTRA_TYPE, t.name());
            intent.putExtra(NotificationRouting.EXTRA_ID, key);
            // Unique data so the tap never matches the root intent of a task a cold-start tap
            // created (LoginActivity root); otherwise Android just brings that task to front.
            intent.setData(Uri.parse(NotificationRouting.tapData(System.currentTimeMillis())));
            // No FLAG_ACTIVITY_CLEAR_TOP (ledger ruling S4): LoginActivity stays at the bottom of
            // the task, so CLEAR_TOP would destroy a live MainActivity and any board above it.
            // A warm tap lands on a fresh LoginActivity that forwards to MainActivity at once.
            int id = NotificationRouting.notificationId(t, key);
            PendingIntent pendingIntent = PendingIntent.getActivity(this, id, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Uri notificationSoundUri = soundUri(t);
            NotificationCompat.Builder notificationBuilder = new NotificationCompat.Builder(this, NotificationRouting.channelFor(t))
                    .setSmallIcon(R.drawable.ic_radio_button_unchecked)
                    .setContentTitle("Pente Live")
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(localMsgStr))
                    .setAutoCancel(true)
                    .setSound(notificationSoundUri)
                    .setSilent(visible && inAppSoundsOff)
                    .setContentIntent(pendingIntent);

            NotificationManager notificationManager =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (notificationManager != null) {
                notificationManager.notify(id, notificationBuilder.build());
            }
        } else if (visible && !inAppSoundsOff) {
            playInAppSound(soundUri(t));
        }

        if (visible) {
            // The home toast would duplicate a heads-up notification, so it only carries the
            // text when no system notification was posted.
            sendBroadcasts(t, data, post ? null : localMsgStr);
        }
    }

    private String bodyText(NotificationRouting.Type t, Map<String, String> data, String messageStr) {
        String raw = messageStr == null ? "" : messageStr;
        String[] p;
        switch (t) {
            case MOVE:
                p = NotificationRouting.moveParts(messageStr);
                return p == null ? raw : getString(R.string.is_your_move_against, p[1], p[0]);
            case INVITATION:
                p = NotificationRouting.inviteParts(messageStr);
                return p == null ? raw : getString(R.string.has_invited_you, p[0], p[1]);
            case MESSAGE:
                p = NotificationRouting.messageParts(messageStr);
                return p == null ? raw : getString(R.string.new_message_from, p[0], p[1]);
            case LIVE:
                String player = data.get("liveBroadCastPlayer");
                String game = data.get("liveBroadCastGame");
                return player == null || game == null ? raw : getString(R.string.live_game_alert, player, game);
            case REGISTERED:
                return getString(R.string.registered_for_notifications);
            default:
                return raw;
        }
    }

    private Uri soundUri(NotificationRouting.Type t) {
        int res = t == NotificationRouting.Type.LIVE ? R.raw.newplayersound : R.raw.pentelivenotificationsound;
        return Uri.parse("android.resource://" + getPackageName() + "/" + res);
    }

    private void playInAppSound(Uri notificationSoundUri) {
        try {
            if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                mediaPlayer.reset();
            }
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(getApplicationContext(), notificationSoundUri);
            AudioAttributes att = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            mediaPlayer.setAudioAttributes(att);
            mediaPlayer.setOnPreparedListener(MediaPlayer::start);
            mediaPlayer.prepare();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /** In-app broadcasts: board refresh for a move, and the home refresh (+ optional toast text). */
    private void sendBroadcasts(NotificationRouting.Type t, Map<String, String> data, String toastText) {
        if (t == NotificationRouting.Type.MOVE && data.get("gameID") != null) {
            Intent intent = new Intent("unique_name_computer");
            intent.setPackage(getPackageName());
            intent.putExtra("gameID", data.get("gameID"));
            sendBroadcast(intent);
        }
        Intent intent = new Intent("unique_name");
        intent.setPackage(getPackageName());
        if (toastText != null) {
            intent.putExtra("message", toastText);
        }
        sendBroadcast(intent);
    }
}
