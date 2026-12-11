package be.submanifold.pentelive;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Html;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import android.widget.ToggleButton;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.firebase.messaging.FirebaseMessaging;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Date;

import be.submanifold.pentelive.liveGameRoom.LiveGameRoom;
import be.submanifold.pentelive.liveGameRoom.LiveGameRoomActivity;
import be.submanifold.pentelive.net.AuthedHttp;
import be.submanifold.pentelive.net.NetErrors;
import be.submanifold.pentelive.net.LoginResponse;


/**
 * A login screen that offers login via email/password.
 */
public class LoginActivity extends AppCompatActivity
//        implements LoaderCallbacks<Cursor>
{

    private static final String TAG = "LoginActivity";

    /**
     * Keep track of the login task to ensure we can cancel it if requested.
     */
    private UserLoginTask mAuthTask = null;

    // UI references.
    private AutoCompleteTextView mEmailView;
    private EditText mPasswordView;
    private View mProgressView;
    private View mLoginFormView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Warm notification tap: MainActivity is alive, so skip login and bring it to the front
        // with the route. REORDER_TO_FRONT (no CLEAR_TOP, ledger ruling S4) keeps any board
        // above it in the back stack, so a staged stone is not lost. Decided at tap time.
        if (getIntent().hasExtra(NotificationRouting.EXTRA_TYPE) && MyApplication.isMainAlive()) {
            Intent i = new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    .putExtra(NotificationRouting.EXTRA_TYPE, getIntent().getStringExtra(NotificationRouting.EXTRA_TYPE))
                    .putExtra(NotificationRouting.EXTRA_ID, getIntent().getStringExtra(NotificationRouting.EXTRA_ID));
            startActivity(i);
            finish();
            return;
        }
        setContentView(R.layout.activity_login);


        // Set up the login form.

        Toolbar myToolbar = findViewById(R.id.toolbar);
        myToolbar.setTitle("penteLive");
        myToolbar.setTitleTextColor(Color.WHITE);
        setSupportActionBar(myToolbar);

        findViewById(R.id.registerButton).setOnClickListener(v -> {
            Intent intent = new Intent(getApplicationContext(), RegisterActivity.class);
            startActivity(intent);
        });

        mEmailView = findViewById(R.id.email);

        mPasswordView = findViewById(R.id.password);
        mPasswordView.setOnEditorActionListener((textView, id, keyEvent) -> {
            if (id == EditorInfo.IME_ACTION_DONE || id == EditorInfo.IME_NULL) {
                attemptLogin();
                return true;
            }
            return false;
        });

        Button mEmailSignInButton = findViewById(R.id.email_sign_in_button);
        mEmailSignInButton.setOnClickListener(view -> attemptLogin());

        mLoginFormView = findViewById(R.id.login_form);
        mProgressView = findViewById(R.id.login_progress);

        findViewById(R.id.facebookButton).setOnClickListener(v -> {
            Uri uri = Uri.parse("https://www.facebook.com/pente.org");
            if (!LinkOpener.allowExternal(this, uri.toString())) {
                return;
            }
            try {
                ApplicationInfo applicationInfo = getPackageManager().getApplicationInfo("com.facebook.katana", 0);
                if (applicationInfo.enabled) {
                    // http://stackoverflow.com/a/24547437/1048340
                    uri = Uri.parse("fb://facewebmodal/f?href=" + "https://www.facebook.com/pente.org");
                }
            } catch (PackageManager.NameNotFoundException ignored) {
            }
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            startActivity(intent);
        });

        findViewById(R.id.rulesButton).setOnClickListener(v -> {
            LinkOpener.openExternal(this, "https://www.pente.org/help/playGameRulesMobile.jsp");
        });
        findViewById(R.id.privacyButton).setOnClickListener(v -> {
            LinkOpener.openExternal(this, "https://www.pente.org/help/helpWindow.jsp?file=privacyPolicy");
        });
        findViewById(R.id.forgot_password_button).setOnClickListener(v -> {
            LinkOpener.openExternal(this, "https://www.pente.org/gameServer/forgotpassword.jsp");
        });


        ((ToggleButton) findViewById(R.id.autoLoginToggle)).setChecked(PrefUtils.getBooleanFromPrefs(LoginActivity.this, PrefUtils.PREFS_AUTOLOGIN_KEY, false));

        ((ToggleButton) findViewById(R.id.autoLoginToggle)).setOnCheckedChangeListener((buttonView, isChecked) -> PrefUtils.saveBooleanToPrefs(LoginActivity.this, PrefUtils.PREFS_AUTOLOGIN_KEY, isChecked));

        final String storedUserName = PrefUtils.getFromPrefs(LoginActivity.this, PrefUtils.PREFS_LOGIN_USERNAME_KEY, null);
        String storedPassword = PrefUtils.getFromPrefs(LoginActivity.this, PrefUtils.PREFS_LOGIN_PASSWORD_KEY, null);
        if (storedUserName != null) {
//            mEmailView = (AutoCompleteTextView) findViewById(R.id.email);
            mEmailView.setText(storedUserName);
        }
        if (storedPassword != null) {
//            mPasswordView = (EditText) findViewById(R.id.password);
            mPasswordView.setText(storedPassword);
        }
        findViewById(R.id.inviteFriendsButton).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.putExtra(Intent.EXTRA_SUBJECT, "Play Pente with me?");
            i.putExtra(Intent.EXTRA_TEXT, Html.fromHtml("You can play with me on your <a href=\"https://itunes.apple.com/us/app/pente-live/id595426592?ls=1&mt=8\">iPhone</a> or <a href=\"https://play.google.com/store/apps/details?id=be.submanifold.pentelive\">Android Phone</a> <br> My username is " + storedUserName, Html.FROM_HTML_MODE_LEGACY));
            startActivity(Intent.createChooser(i, "Invite Friends"));
        });
        findViewById(R.id.getHelpButton).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.putExtra(Intent.EXTRA_SUBJECT, "Android Pente Live help for " + storedUserName);
            startActivity(Intent.createChooser(i, "Get Help"));
        });

        findViewById(R.id.moreSettingsButton).setOnClickListener(v -> {
            Intent intent = new Intent(getApplicationContext(), SettingsActivity.class);
            startActivity(intent);
        });

        if ((storedPassword != null) && (storedUserName != null) && PrefUtils.getBooleanFromPrefs(LoginActivity.this, PrefUtils.PREFS_AUTOLOGIN_KEY, false)) {
            attemptLogin();
        }

        registerBackHandler();
    }

    // Back handling must go through OnBackPressedDispatcher: onBackPressed() is no
    // longer called for back gestures once the app targets API 36 (predictive back).
    private void registerBackHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                MyApplication.setShouldQuit(true);
                finish();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The login screen always counts as "not known non-kid" for outside-link gating,
        // even when reached by back navigation with a session still set.
        PentePlayer.kidStatusKnown = false;
        MyApplication.activityResumed(this);
        if (PrefUtils.getBooleanFromPrefs(LoginActivity.this, PrefUtils.PREFS_REGISTRATIONSUCCESSFUL_KEY, false)) {
            findViewById(R.id.registerLayout).setVisibility(View.GONE);
        } else if (!PrefUtils.getBooleanFromPrefs(LoginActivity.this, PrefUtils.PREFS_NOTREGISTERED_SHOWN_KEY, false) && mAuthTask == null) {
            PrefUtils.saveBooleanToPrefs(LoginActivity.this, PrefUtils.PREFS_NOTREGISTERED_SHOWN_KEY, true);
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle(getString(R.string.not_registered_yet));
            builder.setMessage(getString(R.string.account_needed));
            builder.setPositiveButton(getString(R.string.create_account), (dialogInterface, i) ->
                    startActivity(new Intent(getApplicationContext(), RegisterActivity.class)));
            builder.setNeutralButton(getString(R.string.play_without_account), (dialogInterface, i) -> {
                AlertDialog.Builder pick = new AlertDialog.Builder(LoginActivity.this);
                pick.setItems(new String[]{getString(R.string.play_live_as_guest), getString(R.string.play_ai)}, (d, which) -> {
                    if (which == 0) {
                        Intent intent = new Intent(getApplicationContext(), LiveGameRoomActivity.class);
                        intent.putExtra("room", new LiveGameRoom("Arena", 15999));
                        startActivity(intent);
                    } else {
                        startActivity(new Intent(getApplicationContext(), MMAIActivity.class));
                    }
                });
                pick.show();
            });
            builder.setNegativeButton(getString(R.string.sign_in), null);

            AlertDialog dialog = builder.create();
            dialog.show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        MyApplication.activityPaused();
    }

    /**
     * Attempts to sign in or register the account specified by the login form.
     * If there are form errors (invalid email, missing fields, etc.), the
     * errors are presented and no actual login attempt is made.
     */
    private void attemptLogin() {
        if (mAuthTask != null) {
            return;
        }

        PrefUtils.saveBooleanToPrefs(LoginActivity.this, PrefUtils.PREFS_NOTREGISTERED_SHOWN_KEY, true);

        // Reset errors.
        mEmailView.setError(null);
        mPasswordView.setError(null);

        // Store values at the time of the login attempt.
        String email = mEmailView.getText().toString().toLowerCase(java.util.Locale.ROOT);
        String password = mPasswordView.getText().toString();

        boolean cancel = false;
        View focusView = null;

        // Check for a valid password, if the user entered one.
        if (!TextUtils.isEmpty(password) && !isPasswordValid(password)) {
            mPasswordView.setError(getString(R.string.error_invalid_password));
            focusView = mPasswordView;
            cancel = true;
        }

        // Check for a valid email address.
        if (TextUtils.isEmpty(email)) {
            mEmailView.setError(getString(R.string.error_field_required));
            focusView = mEmailView;
            cancel = true;
        } else if (!isEmailValid(email)) {
            mEmailView.setError(getString(R.string.error_invalid_email));
            focusView = mEmailView;
            cancel = true;
        }

        if (cancel) {
            // There was an error; don't attempt login and focus the first
            // form field with an error.
            focusView.requestFocus();
        } else {
            // Show a progress spinner, and kick off a background task to
            // perform the user login attempt.
            showProgress(true);
            mAuthTask = new UserLoginTask(email, password);
            mAuthTask.execute((Void) null);
        }
    }

    private boolean isEmailValid(String email) {

        //TODO: Replace this with your own logic
        return !email.isEmpty();
    }

    private boolean isPasswordValid(String password) {
        //TODO: Replace this with your own logic
        return password.length() > 4;
    }

    /**
     * Shows the progress UI and hides the login form.
     */
    private void showProgress(final boolean show) {
        // On Honeycomb MR2 we have the ViewPropertyAnimator APIs, which allow
        // for very easy animations. If available, use these APIs to fade-in
        // the progress spinner.
        int shortAnimTime = getResources().getInteger(android.R.integer.config_shortAnimTime);

        mLoginFormView.setVisibility(show ? View.GONE : View.VISIBLE);
        mLoginFormView.animate().setDuration(shortAnimTime).alpha(
                show ? 0 : 1).setListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mLoginFormView.setVisibility(show ? View.GONE : View.VISIBLE);
            }
        });

        mProgressView.setVisibility(show ? View.VISIBLE : View.GONE);
        mProgressView.animate().setDuration(shortAnimTime).alpha(
                show ? 1 : 0).setListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mProgressView.setVisibility(show ? View.VISIBLE : View.GONE);
            }
        });
    }


//    @Override
//    public Loader<Cursor> onCreateLoader(int i, Bundle bundle) {
//        return new CursorLoader(this,
//                // Retrieve data rows for the device user's 'profile' contact.
//                Uri.withAppendedPath(ContactsContract.Profile.CONTENT_URI,
//                        ContactsContract.Contacts.Data.CONTENT_DIRECTORY), ProfileQuery.PROJECTION,
//
//                // Select only email addresses.
//                ContactsContract.Contacts.Data.MIMETYPE +
//                        " = ?", new String[]{ContactsContract.CommonDataKinds.Email
//                .CONTENT_ITEM_TYPE},
//
//                // Show primary email addresses first. Note that there won't be
//                // a primary email address if the user hasn't specified one.
//                ContactsContract.Contacts.Data.IS_PRIMARY + " DESC");
//    }
//
//    @Override
//    public void onLoadFinished(Loader<Cursor> cursorLoader, Cursor cursor) {
//        List<String> emails = new ArrayList<>();
//        cursor.moveToFirst();
//        while (!cursor.isAfterLast()) {
//            emails.add(cursor.getString(ProfileQuery.ADDRESS));
//            cursor.moveToNext();
//        }
//
//        addEmailsToAutoComplete(emails);
//    }
//
//    @Override
//    public void onLoaderReset(Loader<Cursor> cursorLoader) {
//
//    }

    /**
     * Represents an asynchronous login/registration task used to authenticate
     * the user.
     */
    public class UserLoginTask extends BackgroundTask<Void, Boolean> {

        private final String mEmail;
        private final String mPassword;

        private boolean wrongUP = false;

        private String exception = "";

        private IOException failure;

        UserLoginTask(String email, String password) {
            mEmail = email;
            mPassword = password;
        }

        @Override
        protected Boolean doInBackground(Void... params) {
            // TODO: attempt authentication against a network service.

            try {
                // POSTs the credentials in the form body, after clearing the cookie store.
                LoginResponse.Outcome outcome = AuthedHttp.shared().loginFresh(mEmail, mPassword);

                if (outcome == LoginResponse.Outcome.INVALID_CREDENTIALS) {
//                    AlertDialog.Builder builder1 = new AlertDialog.Builder();
//                    builder1.setMessage("Write your message here.");
//                    builder1.setCancelable(true);
//
//                    builder1.setPositiveButton(
//                            "Yes",
//                            new DialogInterface.OnClickListener() {
//                                public void onClick(DialogInterface dialog, int id) {
//                                    dialog.cancel();
//                                }
//                            });
//
//                    builder1.setNegativeButton(
//                            "No",
//                            new DialogInterface.OnClickListener() {
//                                public void onClick(DialogInterface dialog, int id) {
//                                    dialog.cancel();
//                                }
//                            });
//
//                    AlertDialog alert11 = builder1.create();
//                    alert11.show();
                    wrongUP = true;
                    System.out.println("wrong password");
                    return false;
                }
                if (outcome == LoginResponse.Outcome.UNEXPECTED) {
                    throw new IOException("login.jsp did not confirm the login");
                }

            } catch (IOException e1) {
                RedactingLog.e(TAG, "login request failed", e1);
                failure = e1;
                exception = RedactingLog.redacted(e1).toString();
                return false;
            }
//            for (String credential : DUMMY_CREDENTIALS) {
//                String[] pieces = credential.split(":");
//                if (pieces[0].equals(mEmail)) {
//                    // Account exists, return true if the password matches.
//                    return pieces[1].equals(mPassword);
//                }
//            }


            // TODO: register the new account here.
            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {
            mAuthTask = null;
            showProgress(false);

            if (success) {
                FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                            if (!task.isSuccessful()) {
                                return;
                            }

                            // Get new FCM registration token
                            String refreshedToken = task.getResult();
                            // TODO: Implement this method to send any registration to your app's servers.
                            if (refreshedToken != null) {
                                SendTokenTask sendTokenTask = new SendTokenTask(refreshedToken);
                                sendTokenTask.execute((Void) null);
                            }
                        }
                );

                PrefUtils.saveToPrefs(LoginActivity.this, PrefUtils.PREFS_LOGIN_USERNAME_KEY, mEmail);
                PrefUtils.saveToPrefs(LoginActivity.this, PrefUtils.PREFS_LOGIN_PASSWORD_KEY, mPassword);
                Intent intent = new Intent(getApplicationContext(), MainActivity.class);
                PentePlayer player = new PentePlayer(mEmail, mPassword);
                intent.putExtra("pentePlayer", player);
                // Cold notification tap: hand the route to MainActivity once, so a later
                // re-login from this screen does not route again.
                Intent own = getIntent();
                if (own != null && own.hasExtra(NotificationRouting.EXTRA_TYPE)) {
                    intent.putExtra(NotificationRouting.EXTRA_TYPE, own.getStringExtra(NotificationRouting.EXTRA_TYPE));
                    intent.putExtra(NotificationRouting.EXTRA_ID, own.getStringExtra(NotificationRouting.EXTRA_ID));
                    own.removeExtra(NotificationRouting.EXTRA_TYPE);
                    own.removeExtra(NotificationRouting.EXTRA_ID);
                }
                startActivity(intent);
//                finish();
            } else {
                if (wrongUP) {
                    mPasswordView.setError(getString(R.string.error_incorrect_password));
                    mPasswordView.requestFocus();
                    mPasswordView.selectAll();
                    Toast.makeText(LoginActivity.this, R.string.error_incorrect_password, Toast.LENGTH_LONG).show();
                } else {
//                    Toast toast = Toast.makeText(LoginActivity.this, getString(R.string.error_connecting), Toast.LENGTH_LONG);
//                    toast.show();

                    AlertDialog.Builder builder = new AlertDialog.Builder(LoginActivity.this);
                    builder.setTitle(getString(R.string.connection_wrong));
                    builder.setMessage(getString(NetErrors.messageRes(failure)));
                    builder.setPositiveButton(getString(R.string.retry), (dialogInterface, i) -> attemptLogin());
                    builder.setNeutralButton(getString(R.string.play_ai), (dialogInterface, i) -> {
                        Intent intent = new Intent(getApplicationContext(), MMAIActivity.class);
                        startActivity(intent);
                    });
                    builder.setNegativeButton(getString(R.string.send_crash_report), (dialogInterface, i) -> {
                        Intent sendcrash = new Intent(Intent.ACTION_SEND);
                        sendcrash.setType("message/rfc822"); // This line is needed to open the email client
                        sendcrash.putExtra(Intent.EXTRA_EMAIL, new String[]{"rainwolf@submanifold.be"}); // Add the recipient's email
                        sendcrash.putExtra(Intent.EXTRA_SUBJECT, "Login Crash Report");
                        sendcrash.putExtra(Intent.EXTRA_TEXT, exception);
                        startActivity(Intent.createChooser(sendcrash, "Send crash report"));
                    });

                    AlertDialog dialog = builder.create();
                    dialog.show();
                }
            }
        }

        @Override
        protected void onCancelled() {
            mAuthTask = null;
            showProgress(false);
        }
    }


    public class SendTokenTask extends BackgroundTask<Void, Boolean> {

        private final String token;


        SendTokenTask(String token) {
            this.token = token;
        }

        @Override
        protected Boolean doInBackground(Void... params) {
            // TODO: attempt authentication against a network service.

            try {
                String storedUserName = PrefUtils.getFromPrefs(LoginActivity.this, PrefUtils.PREFS_LOGIN_USERNAME_KEY, null);
                String storedPassword = PrefUtils.getFromPrefs(LoginActivity.this, PrefUtils.PREFS_LOGIN_PASSWORD_KEY, null);
                String storedToken = PrefUtils.getFromPrefs(LoginActivity.this, PrefUtils.PREFS_TOKEN_KEY, "");

                Date date = new Date(System.currentTimeMillis()); //or simply new Date();
                long millisNow = date.getTime();
                long millisLastPing = PrefUtils.getLongFromPrefs(LoginActivity.this, PrefUtils.PREFS_TOKENLASTSENT_KEY, 0);
                if (((millisNow - millisLastPing) / (1000 * 3600 * 24) >= 1 && storedPassword != null && storedUserName != null) || !storedToken.equals(token)) {
//                if ((storedPassword != null && storedUserName != null) || !storedToken.equals(token)) {
                    try {
                        URL url = new URL("https://www.pente.org/gameServer/notification?device=android&token=" + token);
                        if (PentePlayer.development) {
                            url = new URL("https://10.0.2.2/gameServer/notification?device=android&token=" + token);
                        }
                        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                        int responseCode = connection.getResponseCode();
                        if (responseCode != 200) {
                            System.out.println("response code for submit was " + responseCode);
                        }

                        StringBuilder output = new StringBuilder();
                        BufferedReader br = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                        String line = "";
                        while ((line = br.readLine()) != null) {
                            output.append(line + "\n");
                        }
                        br.close();
//                        System.out.println("output===============" + token + "\n" + output.toString());

                        if (output.toString().contains("It seems to have worked")) {
                            PrefUtils.saveLongToPrefs(LoginActivity.this, PrefUtils.PREFS_TOKENLASTSENT_KEY, millisNow);
                            PrefUtils.saveToPrefs(LoginActivity.this, PrefUtils.PREFS_TOKEN_KEY, token);
                        }


                    } catch (IOException e1) {
                        e1.printStackTrace();
                    }
                }

                // Add custom implementation, as needed.

            } catch (Exception e1) {
                e1.printStackTrace();
                return false;
            }
//            for (String credential : DUMMY_CREDENTIALS) {
//                String[] pieces = credential.split(":");
//                if (pieces[0].equals(mEmail)) {
//                    // Account exists, return true if the password matches.
//                    return pieces[1].equals(mPassword);
//                }
//            }


            // TODO: register the new account here.
            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {

            if (success) {
            } else {
            }
        }

        @Override
        protected void onCancelled() {
            mAuthTask = null;
            showProgress(false);
        }
    }
}


