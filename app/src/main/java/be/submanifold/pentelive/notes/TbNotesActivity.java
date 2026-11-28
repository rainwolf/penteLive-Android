package be.submanifold.pentelive.notes;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import be.submanifold.pentelive.BackgroundTask;
import be.submanifold.pentelive.MyApplication;
import be.submanifold.pentelive.R;
import be.submanifold.pentelive.StoreActivity;

/** The private note for one turn-based game. Note text is always shown as plain text. */
public class TbNotesActivity extends AppCompatActivity {
    public static final String EXTRA_GID = "gid";

    private static final String KEY_LOADED = "notes_loaded";
    private static final String KEY_UPDATED = "notes_updated";
    private static final String KEY_BASELINE = "notes_baseline";
    private static final String KEY_CONFLICT = "notes_conflict";
    private static final String KEY_CAN_EDIT = "notes_can_edit";

    private String gid;
    private TbNoteEditor editor = new TbNoteEditor();
    private TextView notesBanner;
    private TextView notesServerText;
    private EditText notesInput;
    private Button notesSaveButton;
    private Button notesRenewButton;
    private final OnBackPressedCallback backCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            new AlertDialog.Builder(TbNotesActivity.this)
                    .setTitle(R.string.notes_discard_title)
                    .setPositiveButton(R.string.notes_discard, (d, w) -> finish())
                    .setNegativeButton(R.string.notes_keep_editing, (d, w) -> d.dismiss())
                    .show();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tb_notes);
        Toolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(getString(R.string.notes_title));
        toolbar.setTitleTextColor(Color.WHITE);
        setSupportActionBar(toolbar);

        gid = getIntent().getStringExtra(EXTRA_GID);
        notesBanner = findViewById(R.id.notesBanner);
        notesServerText = findViewById(R.id.notesServerText);
        notesInput = findViewById(R.id.notesInput);
        notesSaveButton = findViewById(R.id.notesSaveButton);
        notesRenewButton = findViewById(R.id.notesRenewButton);

        getOnBackPressedDispatcher().addCallback(this, backCallback);
        notesInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateBackCallback();
            }
        });
        notesRenewButton.setOnClickListener(v -> startActivity(new Intent(this, StoreActivity.class)));
        notesSaveButton.setOnClickListener(v -> {
            notesSaveButton.setEnabled(false);
            new SaveTask(gid, notesInput.getText().toString(), editor.updated()).execute();
        });

        if (savedInstanceState != null && savedInstanceState.getBoolean(KEY_LOADED, false)) {
            Long updated = savedInstanceState.containsKey(KEY_UPDATED)
                    ? Long.valueOf(savedInstanceState.getLong(KEY_UPDATED)) : null;
            editor = TbNoteEditor.restore(updated,
                    savedInstanceState.getString(KEY_BASELINE, ""),
                    savedInstanceState.getString(KEY_CONFLICT),
                    savedInstanceState.getBoolean(KEY_CAN_EDIT, false));
            if (editor.conflictText() != null) {
                showConflict(editor.conflictText());
            }
            applyMode();
            updateBackCallback();
            return;
        }
        notesInput.setEnabled(false);
        notesSaveButton.setEnabled(false);
        new LoadTask(gid).execute();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (editor.isLoaded()) {
            out.putBoolean(KEY_LOADED, true);
            if (editor.updated() != null) {
                out.putLong(KEY_UPDATED, editor.updated());
            }
            out.putString(KEY_BASELINE, editor.baseline());
            out.putString(KEY_CONFLICT, editor.conflictText());
            out.putBoolean(KEY_CAN_EDIT, editor.canEdit());
        }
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

    private void showConflict(String serverText) {
        notesBanner.setText(R.string.notes_conflict);
        notesBanner.setVisibility(View.VISIBLE);
        notesServerText.setText(getString(R.string.notes_conflict_server_version) + "\n" + serverText);
        notesServerText.setVisibility(View.VISIBLE);
    }

    private void hideConflict() {
        notesBanner.setVisibility(View.GONE);
        notesServerText.setVisibility(View.GONE);
    }

    /** Editable or read-only, following the editor's canEdit. */
    private void applyMode() {
        notesInput.setEnabled(true);
        if (editor.canEdit()) {
            notesSaveButton.setEnabled(true);
            notesSaveButton.setVisibility(View.VISIBLE);
            notesRenewButton.setVisibility(View.GONE);
        } else {
            notesInput.setKeyListener(null);
            notesInput.setTextIsSelectable(true);
            notesSaveButton.setVisibility(View.GONE);
            notesRenewButton.setVisibility(View.VISIBLE);
            if (editor.conflictText() == null) {
                notesBanner.setText(R.string.notes_read_only);
                notesBanner.setVisibility(View.VISIBLE);
            }
        }
    }

    private void updateBackCallback() {
        backCallback.setEnabled(editor.isDirty(notesInput.getText().toString()));
    }

    private boolean gone() {
        return isFinishing() || isDestroyed();
    }

    private class LoadTask extends BackgroundTask<Void, TbNotes.Note> {
        private final String gid;

        LoadTask(String gid) {
            this.gid = gid;
        }

        @Override
        protected TbNotes.Note doInBackground(Void... params) {
            return TbNotesClient.load(gid);
        }

        @Override
        protected void onPostExecute(TbNotes.Note note) {
            if (gone()) {
                return;
            }
            notesInput.setEnabled(true);
            notesSaveButton.setEnabled(true);
            if (note == null) {
                Toast.makeText(TbNotesActivity.this, R.string.notes_load_failed, Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            switch (TbNotes.entry(note)) {
                case EDITABLE:
                case READ_ONLY:
                    editor.loaded(note);
                    notesInput.setText(note.note);
                    applyMode();
                    updateBackCallback();
                    break;
                default:
                    TbNotesPrompt.showSubscribersOnly(TbNotesActivity.this, true);
                    break;
            }
        }
    }

    private class SaveTask extends BackgroundTask<Void, TbNotes.SaveResult> {
        private final String gid;
        private final String text;
        private final Long updated;

        SaveTask(String gid, String text, Long updated) {
            this.gid = gid;
            this.text = text;
            this.updated = updated;
        }

        @Override
        protected TbNotes.SaveResult doInBackground(Void... params) {
            return TbNotesClient.save(gid, text, updated);
        }

        @Override
        protected void onPostExecute(TbNotes.SaveResult r) {
            if (gone()) {
                return;
            }
            switch (r.outcome) {
                case SAVED:
                    editor.loaded(r.note);
                    hideConflict();
                    Toast.makeText(TbNotesActivity.this, R.string.notes_saved, Toast.LENGTH_SHORT).show();
                    break;
                case CONFLICT:
                    editor.conflict(r.note);
                    showConflict(r.note.note);
                    break;
                case SUBSCRIBERS_ONLY:
                    Toast.makeText(TbNotesActivity.this, R.string.notes_save_failed_subscribers, Toast.LENGTH_LONG).show();
                    editor.lapsed();
                    break;
                case TOO_LONG:
                    Toast.makeText(TbNotesActivity.this, R.string.notes_too_long, Toast.LENGTH_LONG).show();
                    break;
                default:
                    Toast.makeText(TbNotesActivity.this, R.string.notes_save_failed, Toast.LENGTH_LONG).show();
                    break;
            }
            applyMode();
            updateBackCallback();
        }
    }
}
