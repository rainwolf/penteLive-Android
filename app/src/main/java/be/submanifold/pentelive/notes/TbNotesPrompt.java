package be.submanifold.pentelive.notes;

import android.app.Activity;
import android.content.Intent;

import androidx.appcompat.app.AlertDialog;

import be.submanifold.pentelive.R;
import be.submanifold.pentelive.StoreActivity;

/** Subscribers-only dialog for private notes. */
public final class TbNotesPrompt {
    private TbNotesPrompt() {
    }

    public static void showSubscribersOnly(Activity host, boolean finishHostOnDismiss) {
        AlertDialog.Builder builder = new AlertDialog.Builder(host);
        builder.setTitle(host.getString(R.string.feature_not_available));
        builder.setMessage(host.getString(R.string.notes_subscribers_only));
        builder.setPositiveButton(host.getString(R.string.subscribe_now), (dialog, id) -> {
            host.startActivity(new Intent(host, StoreActivity.class));
            dialog.dismiss();
        });
        builder.setNegativeButton(host.getString(R.string.dismiss), (dialog, id) -> dialog.dismiss());
        if (finishHostOnDismiss) {
            builder.setOnDismissListener(d -> host.finish());
        }
        builder.show();
    }
}
