package be.submanifold.pentelive;

import android.animation.ValueAnimator;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.text.SpannableStringBuilder;
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.view.ViewGroup;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationManagerCompat;

import android.os.Bundle;

import androidx.appcompat.widget.Toolbar;

import android.widget.ToggleButton;

import com.flask.colorpicker.ColorPickerView;
import com.flask.colorpicker.builder.ColorPickerDialogBuilder;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;

import be.submanifold.pentelive.blocked.BlockedPlayersActivity;
import be.submanifold.pentelive.kids.KidAccountsActivity;
import be.submanifold.pentelive.net.PenteUrls;

public class SettingsActivity extends AppCompatActivity {

    ActivityResultLauncher<PickVisualMediaRequest> pickMedia;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        Toolbar myToolbar = findViewById(R.id.my_toolbar);
        myToolbar.setTitle(getString(R.string.settings));
        myToolbar.setTitleTextColor(Color.WHITE);
        setSupportActionBar(myToolbar);

        // Registers a photo picker activity launcher in single-select mode.
        pickMedia = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), photoURI -> {
                // Callback is invoked after the user selects a media item or closes the
                // photo picker.
                if (photoURI != null) {
                    System.out.println("PhotoPicker Selected URI: " + photoURI);
                    Intent takePicture = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    takePicture.putExtra(MediaStore.EXTRA_OUTPUT, photoURI);
                } else {
                    System.out.println("PhotoPicker No media selected");
                }
            });


        ((ToggleButton) findViewById(R.id.avatarToggleButton)).setChecked(PrefUtils.getBooleanFromPrefs(SettingsActivity.this, PrefUtils.PREFS_LOADAVATARS_KEY, false));
        ((ToggleButton) findViewById(R.id.tbOnlyToggleButton)).setChecked(PrefUtils.getBooleanFromPrefs(SettingsActivity.this, PrefUtils.PREFS_TBONLY_KEY, false));
        ((ToggleButton) findViewById(R.id.inAppSoundsToggleButton)).setChecked(PrefUtils.getBooleanFromPrefs(SettingsActivity.this, PrefUtils.PREFS_INAPPSOUNDSOFF_KEY, false));
        ((ToggleButton) findViewById(R.id.noBeginnerWarningsToggleButton)).setChecked(PrefUtils.getBooleanFromPrefs(SettingsActivity.this, PrefUtils.PREFS_NOBEGINNERACCEPTREMIND_KEY, false));
        ((ToggleButton) findViewById(R.id.nameEffectsAnywayToggleButton)).setChecked(PrefUtils.getBooleanFromPrefs(SettingsActivity.this, PrefUtils.PREFS_NAMEEFFECTSANYWAY_KEY, false));
        ((ToggleButton) findViewById(R.id.emailMeToggleButton)).setChecked(PentePlayer.emailMe);
        ((ToggleButton) findViewById(R.id.personalizeAdsToggleButton)).setChecked(PentePlayer.personalizeAds);
        ((ToggleButton) findViewById(R.id.avatarToggleButton)).setOnCheckedChangeListener((buttonView, isChecked) -> {
            PrefUtils.saveBooleanToPrefs(SettingsActivity.this, PrefUtils.PREFS_LOADAVATARS_KEY, isChecked);
            if (!isChecked) {
                PentePlayer.avatars.clear();
                PentePlayer.pendingAvatarChecks.clear();
            }
        });
        ((ToggleButton) findViewById(R.id.tbOnlyToggleButton)).setOnCheckedChangeListener((buttonView, isChecked) -> {
            PrefUtils.saveBooleanToPrefs(SettingsActivity.this, PrefUtils.PREFS_TBONLY_KEY, isChecked);
            PentePlayer.showOnlyTB = isChecked;
        });
        ((ToggleButton) findViewById(R.id.inAppSoundsToggleButton)).setOnCheckedChangeListener((buttonView, isChecked) -> PrefUtils.saveBooleanToPrefs(SettingsActivity.this, PrefUtils.PREFS_INAPPSOUNDSOFF_KEY, isChecked));
        ((ToggleButton) findViewById(R.id.noBeginnerWarningsToggleButton)).setOnCheckedChangeListener((buttonView, isChecked) -> PrefUtils.saveBooleanToPrefs(SettingsActivity.this, PrefUtils.PREFS_NOBEGINNERACCEPTREMIND_KEY, isChecked));
        ((ToggleButton) findViewById(R.id.nameEffectsAnywayToggleButton)).setOnCheckedChangeListener((buttonView, isChecked) -> PrefUtils.saveBooleanToPrefs(SettingsActivity.this, PrefUtils.PREFS_NAMEEFFECTSANYWAY_KEY, isChecked));
        ((ToggleButton) findViewById(R.id.personalizeAdsToggleButton)).setOnCheckedChangeListener((buttonView, isChecked) -> {
            ChangeAdsPersonalizationPreferenceTask task = new ChangeAdsPersonalizationPreferenceTask(isChecked);
            task.execute((Void) null);
        });
        ((ToggleButton) findViewById(R.id.emailMeToggleButton)).setOnCheckedChangeListener((buttonView, isChecked) -> {
            ChangeEmailPreferenceTask task = new ChangeEmailPreferenceTask(isChecked);
            task.execute((Void) null);
        });
        findViewById(R.id.preferencesButton).setOnClickListener(v -> {
            String url = PenteUrls.web("/gameServer/myprofile/prefs");
            Intent intent = new Intent(SettingsActivity.this, WebViewActivity.class);
            intent.putExtra("url", url);
            startActivity(intent);
        });
        findViewById(R.id.subscribeButton).setOnClickListener(v -> openStore());
        findViewById(R.id.restorePurchasesButton).setOnClickListener(v -> MyApplication.billing().resync(true));
        // X1: notifications are owned by the system; this row shows their state and opens them.
        findViewById(R.id.notificationSettingsButton).setOnClickListener(v -> startActivity(
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        View deleteAccount = findViewById(R.id.deleteAccountButton);
        deleteAccount.setVisibility(PentePlayer.shouldTreatAsKid() ? View.GONE : View.VISIBLE);
        deleteAccount.setOnClickListener(v -> {
            Intent intent = new Intent(SettingsActivity.this, WebViewActivity.class);
            intent.putExtra("url", PenteUrls.web("/gameServer/deletePlayer"));
            startActivity(intent);
        });
        findViewById(R.id.blockedPlayersButton).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, BlockedPlayersActivity.class)));
        findViewById(R.id.kidAccountsButton).setVisibility(PentePlayer.shouldTreatAsKid() ? View.GONE : View.VISIBLE);
        findViewById(R.id.kidAccountsButton).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, KidAccountsActivity.class)));
        findViewById(R.id.colorButton).setOnClickListener(v -> {
            if (!PentePlayer.mSubscriber) {
                return;
            }
            ColorPickerDialogBuilder
                    .with(SettingsActivity.this)
                    .setTitle(getString(R.string.choose_color))
                    .initialColor(PentePlayer.myColor)
                    .wheelType(ColorPickerView.WHEEL_TYPE.FLOWER)
                    .density(12)
                    .setOnColorSelectedListener(selectedColor -> {
//                                toast("onColorSelected: 0x" + Integer.toHexString(selectedColor));
                    })
                    .setPositiveButton("ok", (dialog, selectedColor, allColors) -> {
                        PentePlayer.myColor = selectedColor;
                        ChangeColorTask colorTask = new ChangeColorTask("changeNameColor=" + Integer.toHexString(selectedColor).substring(2));
                        colorTask.execute((Void) null);
                    })
                    .setNegativeButton(getString(R.string.cancel), (dialog, which) -> {
                    })
                    .build()
                    .show();
        });
        findViewById(R.id.nameEffectButton).setOnClickListener(v -> chooseNameEffect());
        findViewById(R.id.avatarButton).setOnClickListener(v -> {
            if (!PentePlayer.mSubscriber) {
                return;
            }

            // Launch the photo picker and let the user choose only images.
            pickMedia.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        });
    }

    private void openStore() {
        startActivity(new Intent(this, StoreActivity.class));
    }

    private static NameEffectAccess nameEffectAccess() {
        return NameEffectAccess.of(PentePlayer.isLoggedIn(), PentePlayer.kidStatusKnown, PentePlayer.canChooseNameEffect);
    }

    /** Every row shows the player's own name; its effect plays when the row appears and when it is tapped. */
    private void chooseNameEffect() {
        // asked at the tap, so a purchase made meanwhile counts
        NameEffectAccess access = nameEffectAccess();
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        final Context context = builder.getContext();
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(context, android.R.layout.select_dialog_singlechoice,
                getResources().getStringArray(R.array.name_effects_array)) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, convertView, parent);
                String name = PentePlayer.mPlayerName;
                SpannableStringBuilder text = new SpannableStringBuilder("\n" + getItem(position));
                // without a name color the preview still plays, in the row's own text color
                int color = PentePlayer.myColor != 0 ? PentePlayer.myColor : row.getCurrentTextColor();
                text.insert(0, NameStyle.colored(context, name, color)); // not append: the color span would grow
                text.setSpan(new RelativeSizeSpan(0.8f), name.length() + 1, text.length(), 0);
                NameEffects.setText(parent, row, text, name.length(), position + 1, String.valueOf(position));
                return row;
            }
        };
        final int[] selected = {NameEffectTracker.choiceIndex(PentePlayer.nameEffectChoice)};
        boolean preview = access == NameEffectAccess.PREVIEW;
        builder.setTitle(preview ? R.string.name_effects_patron : R.string.name_effect)
                .setSingleChoiceItems(adapter, selected[0], (dialog, which) -> {
                    selected[0] = which;
                    NameEffects.replay(((AlertDialog) dialog).getListView(), String.valueOf(which));
                })
                .setPositiveButton(preview ? R.string.name_effects_see_patron : android.R.string.ok, (dialog, which) -> {
                    if (preview) {
                        openStore();
                        return;
                    }
                    int choice = selected[0] + 1;
                    if (access.saves(choice, PentePlayer.nameEffectChoice)) {
                        PentePlayer.nameEffectChoice = choice;
                        new ChangeColorTask("changeNameEffect=" + choice).execute((Void) null);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        findViewById(R.id.nameEffectButton).setVisibility(nameEffectAccess() == NameEffectAccess.HIDDEN ? View.GONE : View.VISIBLE);
        // only where it makes a difference: animations are off on this device
        int anyway = ValueAnimator.areAnimatorsEnabled() ? View.GONE : View.VISIBLE;
        findViewById(R.id.nameEffectsAnywayLabel).setVisibility(anyway);
        findViewById(R.id.nameEffectsAnywayToggleButton).setVisibility(anyway);
        MyApplication.activityResumed(this);
        MyApplication.billing().attach(this);
        ((Button) findViewById(R.id.notificationSettingsButton)).setText(
                NotificationManagerCompat.from(this).areNotificationsEnabled() ? R.string.notifications_on : R.string.notifications_off);
    }

    @Override
    protected void onPause() {
        super.onPause();
        MyApplication.activityPaused();
    }

    @Override
    protected void onDestroy() {
        MyApplication.billing().detach(this);
        super.onDestroy();
    }


    protected void onActivityResult(int requestCode, int resultCode, Intent imageReturnedIntent) {
        super.onActivityResult(requestCode, resultCode, imageReturnedIntent);
        if (resultCode != RESULT_OK) {
            System.out.println("result kitty fuck " + resultCode);
            return;
        }
        Bitmap imageBitmap = null;
        Uri imageUri = imageReturnedIntent.getData();
        try {
            ContentResolver contentResolver = getContentResolver();
            InputStream inputStream = contentResolver.openInputStream(imageUri);
            BitmapFactory.Options bmOptions = new BitmapFactory.Options();
            bmOptions.inJustDecodeBounds = true;
            int photoW = bmOptions.outWidth;
            int photoH = bmOptions.outHeight;
            // Determine how much to scale down the image
            int scaleFactor = Math.min(photoW / 300, photoH / 300);

            // Decode the image file into a Bitmap sized to fill the View
            bmOptions.inJustDecodeBounds = false;
            bmOptions.inSampleSize = scaleFactor;

            imageBitmap = BitmapFactory.decodeStream(inputStream, null, bmOptions);
            inputStream.close(); // Close the input stream when done
        } catch (FileNotFoundException e) {
            e.printStackTrace();
            // Handle case where the file is not found
        } catch (Exception e) {
            e.printStackTrace();
            // Handle other potential exceptions
        }
        if (imageBitmap == null) {
            return;
        }
        Bitmap bitmap = imageBitmap;

        float maxSize = 300f;
        Bitmap newImg = scaleBitmap(bitmap, maxSize);
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        newImg.compress(Bitmap.CompressFormat.JPEG, 75, stream);
        byte[] byteArray = stream.toByteArray();
        while (byteArray.length > 65535) {
            maxSize -= 10f;
            newImg = scaleBitmap(bitmap, maxSize);
            stream = new ByteArrayOutputStream();
            newImg.compress(Bitmap.CompressFormat.JPEG, 75, stream);
            byteArray = stream.toByteArray();
        }

        UploadAvatarTask avatarTask = new UploadAvatarTask(byteArray);
        avatarTask.execute((Void) null);

//
//        } catch (IOException e) {
//            e.printStackTrace();
//        }
    }

    String mCurrentPhotoPath;

    private File createImageFile() throws IOException {
        // Create an image file name
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(new Date());
        String imageFileName = "JPEG_" + timeStamp + "_";
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        File image = File.createTempFile(
                imageFileName,  /* prefix */
                ".jpg",         /* suffix */
                storageDir      /* directory */
        );

        // Save a file: path for use with ACTION_VIEW intents
        mCurrentPhotoPath = image.getAbsolutePath();
        return image;
    }

    private Bitmap scaleBitmap(Bitmap bm, float maxSize) {
        int width = bm.getWidth();
        int height = bm.getHeight();
        float ratio;
        if (width > height) {
            ratio = maxSize / width;
        } else {
            ratio = maxSize / height;
        }

        bm = Bitmap.createScaledBitmap(bm, (int) (ratio * width), (int) (ratio * height), true);
        return bm;
    }

    private static class UploadAvatarTask extends BackgroundTask<Void, Boolean> {

        private final byte[] bytes;

        UploadAvatarTask(byte[] bytes) {
            this.bytes = bytes;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
                DataOutputStream dataOutputStream;
                String lineEnd = "\r\n";
                String twoHyphens = "--";
                String boundary = "*****";
                //                System.out.println("colorStr was " + colorString);
                URL url = new URL("https://www.pente.org/gameServer/changeAvatar");
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setDoInput(true);//Allow Inputs
                connection.setDoOutput(true);//Allow Outputs
                connection.setUseCaches(false);//Don't use a cached Copy
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Connection", "Keep-Alive");
                connection.setRequestProperty("ENCTYPE", "multipart/form-data");
                connection.setRequestProperty("Content-Type", "multipart/form-data;boundary=" + boundary);
//creating new dataoutputstream
                dataOutputStream = new DataOutputStream(connection.getOutputStream());

                //writing bytes to data outputstream
                dataOutputStream.writeBytes(twoHyphens + boundary + lineEnd);
                dataOutputStream.writeBytes("Content-Disposition: form-data; name=\"avatar\";filename=\""
                        + 1 + "\"" + lineEnd);
                dataOutputStream.writeBytes("Content-Type: image/jpg" + lineEnd);
                dataOutputStream.writeBytes(lineEnd);
                dataOutputStream.write(bytes, 0, bytes.length);
                dataOutputStream.writeBytes(lineEnd);
                dataOutputStream.writeBytes(twoHyphens + boundary + twoHyphens + lineEnd);


                dataOutputStream.flush();
                dataOutputStream.close();

                int responseCode = connection.getResponseCode();
                if (responseCode != 200) {
                    System.out.println("response code for loadplayer was " + responseCode);
                    return false;
                }

                StringBuilder output = new StringBuilder();
                BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
//                System.out.println("output===============" + br);
                String line = "";
                while ((line = br.readLine()) != null) {
                    output.append(line + "\n");
                }
                br.close();

                System.out.println(output);


            } catch (IOException e1) {
                e1.printStackTrace();
                return false;
            }

            // TODO: register the new account here.
            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {

        }

        @Override
        protected void onCancelled() {
        }
    }

    private static class ChangeColorTask extends BackgroundTask<Void, Boolean> {

        private final String change;

        ChangeColorTask(String change) {
            this.change = change;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
                URL url = new URL("https://www.pente.org/gameServer/changeColor?" + change);
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                int responseCode = connection.getResponseCode();
                if (responseCode != 200) {
                    System.out.println("response code for loadplayer was " + responseCode);
                    return false;
                }

                StringBuilder output = new StringBuilder();
                BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
//                System.out.println("output===============" + br);
                String line = "";
                while ((line = br.readLine()) != null) {
                    output.append(line + "\n");
                }
                br.close();

//                System.out.println(output);

                String dashboardString = output.toString();

            } catch (IOException e1) {
                e1.printStackTrace();
                return false;
            }

            // TODO: register the new account here.
            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {

        }

        @Override
        protected void onCancelled() {
        }
    }

    private static class ChangeEmailPreferenceTask extends BackgroundTask<Void, Boolean> {

        private final boolean emailMe;

        ChangeEmailPreferenceTask(boolean emailMeChoice) {
            this.emailMe = emailMeChoice;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
//                System.out.println("colorStr was " + colorString);
                URL url = new URL("https://www.pente.org/gameServer/changeEmailPreference?emailMe=" +
                        (emailMe ? "Y" : "N"));
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                int responseCode = connection.getResponseCode();
                if (responseCode != 200) {
                    System.out.println("response code for changeEmailPreference was " + responseCode);
                    return false;
                }

                StringBuilder output = new StringBuilder();
                BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
//                System.out.println("output===============" + br);
                String line = "";
                while ((line = br.readLine()) != null) {
                    output.append(line + "\n");
                }
                br.close();

//                System.out.println(output);

                String dashboardString = output.toString();

            } catch (IOException e1) {
                e1.printStackTrace();
                return false;
            }

            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {
            if (success) {
                PentePlayer.emailMe = emailMe;
            }
        }

        @Override
        protected void onCancelled() {
        }
    }

    private class ChangeAdsPersonalizationPreferenceTask extends BackgroundTask<Void, Boolean> {

        private final boolean personalizeAds;

        ChangeAdsPersonalizationPreferenceTask(boolean personalizeAds) {
            this.personalizeAds = personalizeAds;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
//                System.out.println("colorStr was " + colorString);
                URL url = new URL("https://www.pente.org/gameServer/changeAdsPreference?personalizeAds=" +
                        (personalizeAds ? "Y" : "N"));
                if (PentePlayer.development) {
                    new URL("https://10.0.2.2/gameServer/changeAdsPreference?personalizeAds=" +
                            (personalizeAds ? "Y" : "N"));
                }
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                int responseCode = connection.getResponseCode();
                if (responseCode != 200) {
                    System.out.println("response code for personalizeAdsPreference was " + responseCode);
                    return false;
                }

                StringBuilder output = new StringBuilder();
                BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
//                System.out.println("output===============" + br);
                String line = "";
                while ((line = br.readLine()) != null) {
                    output.append(line + "\n");
                }
                br.close();

//                System.out.println(output);

                String dashboardString = output.toString();

            } catch (IOException e1) {
                e1.printStackTrace();
                return false;
            }

            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {
            if (success) {
                PentePlayer.personalizeAds = personalizeAds;
                PrefUtils.saveBooleanToPrefs(SettingsActivity.this, PrefUtils.PREFS_PERSONALIZEDADS_KEY, personalizeAds);
            }
        }

        @Override
        protected void onCancelled() {
        }
    }

}
