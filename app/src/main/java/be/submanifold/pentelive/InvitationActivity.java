package be.submanifold.pentelive;

import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;

import java.io.IOException;
import java.util.ArrayList;

import be.submanifold.pentelive.net.AuthedHttp;
import be.submanifold.pentelive.net.NetErrors;
import be.submanifold.pentelive.net.ServerReply;


public class InvitationActivity extends AppCompatActivity {


    private String opponent = null;
    private String gameType = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invitation);
        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Invitations");
        toolbar.setTitleTextColor(Color.WHITE);
        setSupportActionBar(toolbar);

        Bundle extras = getIntent().getExtras();
        if (extras != null) {
            this.opponent = extras.getString("opponent");
            this.gameType = extras.getString("gameType");
        }
        if (getOpponent() != null) {
            ((AutoCompleteTextView) findViewById(R.id.opponent)).setText(getOpponent());
        }
        findViewById(R.id.opponent).setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            }
        });

        Spinner spinner = findViewById(R.id.gameTypeSpinner);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(this,
                R.array.turn_based_game_types_array, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner = findViewById(R.id.timeoutSpinner);
        adapter = ArrayAdapter.createFromResource(this,
                R.array.timeout_array, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(6);
        spinner = findViewById(R.id.restrictionSpinner);
        adapter = ArrayAdapter.createFromResource(this,
                R.array.restriction_array, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);

        Button button = findViewById(R.id.sendInvitationButton);
        if (button != null) button.setOnClickListener(v -> {
            String opponentName = ((AutoCompleteTextView) findViewById(R.id.opponent)).getText().toString().toLowerCase(java.util.Locale.ROOT);
            String gameType = "";
            switch (((Spinner) findViewById(R.id.gameTypeSpinner)).getSelectedItemPosition()) {
                case 0:
                    gameType = "51";
                    break;
                case 1:
                    gameType = "53";
                    break;
                case 2:
                    gameType = "55";
                    break;
                case 3:
                    gameType = "57";
                    break;
                case 4:
                    gameType = "59";
                    break;
                case 5:
                    gameType = "61";
                    break;
                case 6:
                    gameType = "63";
                    break;
                case 7:
                    gameType = "65";
                    break;
                case 8:
                    gameType = "67";
                    break;
                case 9:
                    gameType = "69";
                    break;
                case 10:
                    gameType = "71";
                    break;
                case 11:
                    gameType = "73";
                    break;
                case 12:
                    gameType = "75";
                    break;
                case 13:
                    gameType = "77";
                    break;
                case 14:
                    gameType = "79"; // Swap2-Keryo (TB_SWAP2KERYO) — position had no case before
                    break;
                case 15:
                    gameType = "81"; // Renju (TB_RENJU)
                    break;
            }
            String timeout = ((Spinner) findViewById(R.id.timeoutSpinner)).getSelectedItem().toString();
            String rated = ((ToggleButton) findViewById(R.id.ratedToggleButton)).isChecked() ? "Y" : "N";
            String restriction = "";
            switch (((Spinner) findViewById(R.id.restrictionSpinner)).getSelectedItemPosition()) {
                case 0:
                    restriction = "B";
                    break;
                case 1:
                    restriction = "A";
                    break;
                case 2:
                    restriction = "N";
                    break;
                case 3:
                    restriction = "L";
                    break;
                case 4:
                    restriction = "H";
                    break;
                case 5:
                    restriction = "S";
                    break;
                case 6:
                    restriction = "C";
                    break;
            }
            String playAs = ((ToggleButton) findViewById(R.id.playAsToggleButton)).isChecked() ? "2" : "1";
            String privateGame = ((ToggleButton) findViewById(R.id.privateToggleButton)).isChecked() ? "Y" : "N";
            SendInvitationTask submitTask = new SendInvitationTask(opponentName, gameType, timeout, rated, restriction, playAs, privateGame);
            button.setEnabled(false);
            submitTask.execute((Void) null);
        });

        AutoCompleteTextView actv = findViewById(R.id.opponent);
        ArrayAdapter<String> acAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, new ArrayList<String>(PrefUtils.getPlayers(InvitationActivity.this)));
        actv.setAdapter(acAdapter);

        if (getGameType() != null) {
            try {
                int gameInt = Integer.parseInt(getGameType());
                ((Spinner) findViewById(R.id.gameTypeSpinner)).setSelection((gameInt - 51) / 2);
            } catch (NumberFormatException e) {

            }
        } else {
            ((Spinner) findViewById(R.id.gameTypeSpinner)).setSelection(PrefUtils.getIntFromPrefs(InvitationActivity.this, PrefUtils.PREFS_INVITATIONGAME_KEY, 0));
            ((Spinner) findViewById(R.id.timeoutSpinner)).setSelection(PrefUtils.getIntFromPrefs(InvitationActivity.this, PrefUtils.PREFS_INVITATIONDAYS_KEY, 6));
            ((Spinner) findViewById(R.id.restrictionSpinner)).setSelection(PrefUtils.getIntFromPrefs(InvitationActivity.this, PrefUtils.PREFS_INVITATIONRESTRICTION_KEY, 0));
        }

        ((ToggleButton) findViewById(R.id.ratedToggleButton)).setOnCheckedChangeListener((buttonView, isChecked) -> {
            if ((isChecked)) {
                findViewById(R.id.privateLabel).setVisibility(View.GONE);
                findViewById(R.id.privateToggleButton).setVisibility(View.GONE);
            } else {
                findViewById(R.id.privateLabel).setVisibility(View.VISIBLE);
                findViewById(R.id.privateToggleButton).setVisibility(View.VISIBLE);
            }
            updatePlayAsVisibility();
        });

        ((Spinner) findViewById(R.id.gameTypeSpinner)).setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updatePlayAsVisibility();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        updatePlayAsVisibility();
    }

    // Color choice (playAs) is offered for unrated games always, and for rated games only when
    // the selected game lets the server honor a chosen color (NewGameServlet): Go (pos 9=TB_GO/69,
    // 10=TB_GO9/71, 11=TB_GO13/73) and Renju (pos 15=TB_RENJU/81). Private stays rated-only.
    private void updatePlayAsVisibility() {
        boolean rated = ((ToggleButton) findViewById(R.id.ratedToggleButton)).isChecked();
        int position = ((Spinner) findViewById(R.id.gameTypeSpinner)).getSelectedItemPosition();
        boolean allowColorChoice = !rated
                || position == 9   // TB_GO (69)
                || position == 10  // TB_GO9 (71)
                || position == 11  // TB_GO13 (73)
                || position == 15; // TB_RENJU (81)
        int visibility = allowColorChoice ? View.VISIBLE : View.GONE;
        findViewById(R.id.playAsLabel).setVisibility(visibility);
        findViewById(R.id.playAsToggleButton).setVisibility(visibility);
    }

    @Override
    protected void onResume() {
        super.onResume();
        MyApplication.activityResumed(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        MyApplication.activityPaused();
    }


    public String getOpponent() {
        return opponent;
    }

    public void setOpponent(String opponent) {
        this.opponent = opponent;
    }

    public String getGameType() {
        return gameType;
    }

    public void setGameType(String gameType) {
        this.gameType = gameType;
    }

    public class SendInvitationTask extends BackgroundTask<Void, ServerReply> {

        private final String opponentName;
        private final String gameType;
        private final String timeout;
        private final String rated;
        private final String restriction;
        private final String playAs;
        private final String privateGame;

        SendInvitationTask(String opponentName, String gameType, String timeout, String rated, String restriction, String playAs, String privateGame) {
            this.opponentName = opponentName;
            this.gameType = gameType;
            this.timeout = timeout;
            this.rated = rated;
            this.restriction = restriction;
            this.playAs = playAs;
            this.privateGame = privateGame;
        }

        @Override
        protected ServerReply doInBackground(Void... params) {
            try {
                String urlParameters = "mobile=&invitee=" + opponentName + "&game=" + gameType +
                        "&daysPerMove=" + timeout + "&rated=" + rated + "&invitationRestriction=" +
                        restriction + "&playAs=" + playAs + "&privateGame=" + privateGame;
                AuthedHttp.Reply reply = AuthedHttp.shared().postFormReturningErrors("/gameServer/tb/newGame", urlParameters, AuthedHttp.DEFAULT_TIMEOUT_MS);
                // A 302 to empty.jsp is the success answer.
                return ServerReply.fromMobileReply(reply.code, reply.body);
            } catch (IOException e1) {
                e1.printStackTrace();
                return ServerReply.network(e1);
            }
        }

        @Override
        protected void onPostExecute(final ServerReply r) {
            Button sendButton = findViewById(R.id.sendInvitationButton);
            if (sendButton != null) {
                sendButton.setEnabled(true);
            }
            if (isFinishing() || isDestroyed()) {
                return;
            }
            switch (r.kind) {
                case OK:
                    NotificationAsk.markPending(InvitationActivity.this);   // X1 trigger
                    if ("".equals(opponentName)) {
                        int remainingCredit = PrefUtils.getIntFromPrefs(InvitationActivity.this, PrefUtils.PREFS_OPENINVITATIONCREDIT_KEY, 2) + 2;
                        PrefUtils.saveIntToPrefs(InvitationActivity.this, PrefUtils.PREFS_OPENINVITATIONCREDIT_KEY, remainingCredit);
                    } else {
                        PrefUtils.savePlayerToPrefs(InvitationActivity.this, opponentName);
                        MainActivity.sentInvitationToHighlight = opponentName;
                    }
                    PrefUtils.saveIntToPrefs(InvitationActivity.this, PrefUtils.PREFS_INVITATIONDAYS_KEY, ((Spinner) findViewById(R.id.timeoutSpinner)).getSelectedItemPosition());
                    PrefUtils.saveIntToPrefs(InvitationActivity.this, PrefUtils.PREFS_INVITATIONGAME_KEY, ((Spinner) findViewById(R.id.gameTypeSpinner)).getSelectedItemPosition());
                    PrefUtils.saveIntToPrefs(InvitationActivity.this, PrefUtils.PREFS_INVITATIONRESTRICTION_KEY, ((Spinner) findViewById(R.id.restrictionSpinner)).getSelectedItemPosition());
                    Toast.makeText(InvitationActivity.this,
                            opponentName.isEmpty() ? getString(R.string.open_invitation_posted) : getString(R.string.invitation_sent_to, opponentName),
                            Toast.LENGTH_SHORT).show();
                    finish();
                    break;
                case REJECTED:
                    if (r.serverText != null && r.serverText.startsWith("Player not found")) {
                        ((AutoCompleteTextView) findViewById(R.id.opponent)).setError(getString(R.string.no_such_user));
                    } else {
                        new AlertDialog.Builder(InvitationActivity.this)
                                .setTitle(R.string.invitation_not_sent)
                                .setMessage(r.serverText != null ? r.serverText : getString(R.string.err_other))
                                .setPositiveButton(android.R.string.ok, null)
                                .show();
                    }
                    break;
                default:
                    new AlertDialog.Builder(InvitationActivity.this)
                            .setTitle(R.string.invitation_not_sent)
                            .setMessage(NetErrors.messageRes(r.error))
                            .setPositiveButton(R.string.retry, (d, w) -> {
                                if (sendButton != null) {
                                    sendButton.setEnabled(false);
                                }
                                new SendInvitationTask(opponentName, gameType, timeout, rated, restriction, playAs, privateGame).execute((Void) null);
                            })
                            .setNegativeButton(android.R.string.cancel, null)
                            .show();
                    break;
            }
        }
    }

}
