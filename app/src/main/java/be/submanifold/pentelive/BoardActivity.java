package be.submanifold.pentelive;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Point;
import android.util.DisplayMetrics;
import android.os.Build;
import android.os.Bundle;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.IntentCompat;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import android.view.HapticFeedbackConstants;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;

import be.submanifold.pentelive.net.AuthedHttp;
import be.submanifold.pentelive.net.NetErrors;
import be.submanifold.pentelive.net.ServerReply;
import be.submanifold.pentelive.notes.TbNotes;
import be.submanifold.pentelive.notes.TbNotesActivity;
import be.submanifold.pentelive.notes.TbNotesClient;
import be.submanifold.pentelive.notes.TbNotesPrompt;

public class BoardActivity extends AppCompatActivity {

    private BoardView board;
    private View messageView;
    private AlertDialog messageWindow;
    public Animation rotation;
    public ImageView messageIcon;
//    private int untilMove;

    private Game game;
    private final char[] coordinateLetters = {'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'J', 'K', 'L', 'M', 'N', 'O', 'P', 'Q', 'R', 'S', 'T'};

    private ResignTask resignTask;
    private CancelTask cancelTask;

    // TB renju draw offer: armed = DRAW? toggled on, sent with the next move; the two guard
    // flags make the incoming-offer dialog / pending-offer toast fire once per offer, not per frame.
    private boolean renjuDrawArmed = false;
    private boolean drawDialogShown = false;
    private boolean drawPendingToastShown = false;

    // InflateParams: messageView is AlertDialog content (setView) and messageIcon is a menu action view
    // (setActionView); neither has a parent at inflation time.
    @SuppressLint("InflateParams")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_board);
        Toolbar toolbar = findViewById(R.id.toolbar);

        messageView = ((LayoutInflater) getSystemService(Context.LAYOUT_INFLATER_SERVICE)).inflate(R.layout.in_game_message, null, false);
        if (PentePlayer.isKid()) {
            ((EditText) messageView.findViewById(R.id.messageInput)).setHint(R.string.kid_chat_hint);
        }
        messageIcon = (ImageView) ((LayoutInflater) getSystemService(Context.LAYOUT_INFLATER_SERVICE)).inflate(R.layout.message_icon, null);
        messageIcon.setImageTintList(Helpers.tintList(this));
        rotation = AnimationUtils.loadAnimation(BoardActivity.this, R.anim.rotation_animation);
        rotation.setRepeatCount(Animation.INFINITE);

        board = findViewById(R.id.boardView);
        board.setBoardActivity(this);
        this.game = IntentCompat.getParcelableExtra(getIntent(), "game", Game.class);
        game.parseGame(board);
        toolbar.setTitle(game.getGameType());
        setSupportActionBar(toolbar);
        board.setGame(game);


//        if (PentePlayer.mShowAds) {
//            ((AdView) findViewById(R.id.boardAdView)).loadAd(new AdRequest.Builder().build());
//        } else {
//            ((AdView) findViewById(R.id.boardAdView)).setVisibility(View.GONE);
//        }

        setRegularSubmitListener();

        renjuDrawArmed = false;
        Button renjuPass = findViewById(R.id.renjuPassButton);
        Button renjuDraw = findViewById(R.id.renjuDrawButton);
        if (renjuPass != null) renjuPass.setOnClickListener(v -> {
            if (!game.isActive()) return;
            // PASS = renju move 225 (gridSize*gridSize); plain move, so renjuAction is null.
            // Carries the armed draw offer when DRAW? is toggled on.
            sendMove("225", msg(), null, renjuDrawArmed, true, () -> {
                renjuDrawArmed = false;
                updateRenjuTbButtons();
            });
        });
        if (renjuDraw != null) renjuDraw.setOnClickListener(v -> {
            renjuDrawArmed = !renjuDrawArmed;
            updateRenjuTbButtons();
            if (renjuDrawArmed) {
                Toast.makeText(this, getString(R.string.draw_offer_armed), Toast.LENGTH_LONG).show();
            }
        });

        Button button = findViewById(R.id.playAsWhiteButton);
        if (button != null) button.setOnClickListener(v -> {
            if (game.isRenju() && "SWAP".equals(game.renjuPhase)) {
                // take over the opponent's side: no stone (server ignores the payload).
                // renjuChosen is set only on success, so a failed send keeps the board locked.
                sendMove("1", msg(), "swap", false, true, () -> board.renjuChosen = true);
                return;
            }
            if (game.isSwap2()) {
                sendMove("0", ((EditText) messageView.findViewById(R.id.messageInput)).getText().toString(), null, false, true, null);
            } else {
                findViewById(R.id.dPenteLayout).setVisibility(View.INVISIBLE);
                findViewById(R.id.submitLayout).setVisibility(View.VISIBLE);
                board.dPenteChosen = true;
//                ((TextView) findViewById(R.id.capturesLabel)).setVisibility(View.VISIBLE);
                Toast.makeText(BoardActivity.this, getString(R.string.place_stone_submit),
                        Toast.LENGTH_LONG).show();
            }
        });
        button = findViewById(R.id.playAsBlackButton);
        if (button != null) button.setOnClickListener(v -> {
            if (game.isRenju() && "SWAP".equals(game.renjuPhase)) {
                board.renjuChosen = true;
                int window = game.getMovesList().size();
                // reveal the board and submit the placement as a single `move` request
                findViewById(R.id.dPenteLayout).setVisibility(View.INVISIBLE);
                findViewById(R.id.submitLayout).setVisibility(View.VISIBLE);
                if (window == 4) {
                    // move-4 "Don't swap" = Branch A: place your single 5th stone in the central
                    // 9x9 box (radius 4), sent as one `move`. Branch B (offer ten) is the separate
                    // "Place 10" button (swap2PassButton), not this decline path.
                    board.renjuBoxRadius = 4;
                    board.renjuOfferMode = false;
                } else {
                    // windows 1-3: place the single bundled stone in the central box. Buttons-
                    // only UI: no instructional toast — the green box overlay shows the legal area.
                    board.renjuBoxRadius = RenjuSwapWindow.dontSwapBoxRadius(window); // 1/2/3 -> 3x3/5x5/7x7; 5+ -> 0 (full board)
                }
                // Re-draw so styleRenjuSubmit renders the initial greyed/disabled submit
                // ("submit 0/10" for offer collection, or "submit" for single placement).
                board.invalidate();
                return;
            }
            if (game.isSwap2()) {
                findViewById(R.id.dPenteLayout).setVisibility(View.INVISIBLE);
                findViewById(R.id.submitLayout).setVisibility(View.VISIBLE);
                board.swap2Chosen = true;
                Toast.makeText(BoardActivity.this, getString(R.string.place_stone_submit),
                        Toast.LENGTH_LONG).show();
            } else {
                sendMove("0", ((EditText) messageView.findViewById(R.id.messageInput)).getText().toString(), null, false, true, null);
            }
        });

        button = findViewById(R.id.swap2PassButton);
        if (button != null) button.setOnClickListener(v -> {
            if (game.isRenju() && "SWAP".equals(game.renjuPhase)) {
                if (!RenjuSwapWindow.showPlaceTen(game.getMovesList().size())) return;
                // move-4 "Place 10" = Branch B: decline the swap and offer ten 5th-move
                // candidates, submitted as one `move` once the tenth is placed.
                board.renjuChosen = true;
                findViewById(R.id.dPenteLayout).setVisibility(View.INVISIBLE);
                findViewById(R.id.submitLayout).setVisibility(View.VISIBLE);
                board.renjuOfferMode = true;
                board.renjuBoxRadius = 0;
                if (board.renjuPicks != null) board.renjuPicks.clear();
                board.invalidate();
                return;
            }
            if (game.isSwap2()) {
                if (game.swap2Choice) {
                    Toast.makeText(BoardActivity.this, getString(R.string.place_2_stones_submit),
                            Toast.LENGTH_LONG).show();
                    findViewById(R.id.dPenteLayout).setVisibility(View.INVISIBLE);
                    findViewById(R.id.submitLayout).setVisibility(View.VISIBLE);
                    board.swap2Chosen = true;
                    board.swap2WillPass = true;
                }
            }
        });
        // Swipe on the board and the back/forward buttons share navBack/navForward.
        // Swipe: finger left = back, finger right = forward (like iOS).
        board.setOnSwipeListener(new BoardView.OnSwipeListener() {
            @Override
            public void onSwipeLeft() {
                navBack();
            }

            @Override
            public void onSwipeRight() {
                navForward();
            }
        });
        button = findViewById(R.id.backButton);
        if (button != null) {
            button.setOnClickListener(v -> navBack());
            // Long press jumps to the first position; returning true keeps the click from also firing.
            button.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                navFirst();
                return true;
            });
        }
        button = findViewById(R.id.forwardButton);
        if (button != null) {
            button.setOnClickListener(v -> navForward());
            button.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                navLast();
                return true;
            });
        }

        toolbar.setOnMenuItemClickListener(menuItem -> {
            int id = menuItem.getItemId();
            if (id == R.id.action_cancel_resign) {
                if (!game.isActive()) {
                    return false;
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(BoardActivity.this);
                if (PentePlayer.mSubscriber && (game.isCanHide() || game.isCanUnHide())) {
                    String[] options = {getString(R.string.resign), getString(R.string.request_cancel), game.getHideString(), getString(R.string.dismiss)};
                    builder.setItems(options, (dialog, which) -> {
                        switch (which) {
                            case 0:
                                resignTask = new ResignTask(game.getGameID());
                                askConfirmation(true);
                                break;
                            case 1:
                                cancelTask = new CancelTask(game.getSetID());
                                askConfirmation(false);
                                break;
                            case 2:
                                game.changeHideString();
                                break;
                        }
                        // the user clicked on colors[which]
                    });

                } else {
                    String[] options = {getString(R.string.resign), getString(R.string.request_cancel), getString(R.string.dismiss)};
                    builder.setItems(options, (dialog, which) -> {
                        switch (which) {
                            case 0:
                                resignTask = new ResignTask(game.getGameID());
                                askConfirmation(true);
                                break;
                            case 1:
                                cancelTask = new CancelTask(game.getSetID());
                                askConfirmation(false);
                                break;
                        }
                    });
                }
                builder.show();
                return true;
            } else if (id == R.id.action_lock) {
                boolean staywithgame = PrefUtils.getBooleanFromPrefs(BoardActivity.this, PrefUtils.PREFS_STAYWITHGAME_KEY, false);
                if (staywithgame) {
                    menuItem.setIcon(R.drawable.ic_action_lock_open);
                } else {
                    menuItem.setIcon(R.drawable.ic_action_lock_closed);
                }
                PrefUtils.saveBooleanToPrefs(BoardActivity.this, PrefUtils.PREFS_STAYWITHGAME_KEY, !staywithgame);
                return true;
            } else if (id == R.id.action_notes) {
                openNotes();
                return true;
            } else if (id == R.id.go_territory) {
                game.getTerritories();
                board.invalidate();
                AlertDialog.Builder builder = new AlertDialog.Builder(BoardActivity.this);
                builder.setTitle(getString(R.string.score));
                int p1Territory = game.getGoTerritoryByPlayer().get(1).size(),
                        p2Territory = game.getGoTerritoryByPlayer().get(2).size(),
                        p1Stones = game.getMovesForValue(2).size(),
                        p2Stones = game.getMovesForValue(1).size();
                builder.setMessage(getString(R.string.scorestring, p1Territory, p1Stones, p1Stones + p1Territory, p2Territory, p2Stones, p2Territory + p2Stones + 7));
                builder.setOnDismissListener(dialogInterface -> {
                    if (!game.isGoMarkStones()) {
                        game.getGoTerritoryByPlayer().get(1).clear();
                        game.getGoTerritoryByPlayer().get(2).clear();
                        board.invalidate();
                    }
                });
                AlertDialog dlg = builder.create();
                dlg.setCanceledOnTouchOutside(true);
                Window window = dlg.getWindow();
                WindowManager.LayoutParams wlp = window.getAttributes();
                wlp.gravity = Gravity.BOTTOM;
//                        dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                window.setAttributes(wlp);
                dlg.show();
            }

            return false;
        });
    }

    private void askConfirmation(final boolean trueForResign) {
        final android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(BoardActivity.this);
        if (trueForResign) {
            builder.setTitle(getString(R.string.resign_confirm_title, game.getOpponentName()));
            builder.setMessage(R.string.resign_confirm_message);
            builder.setPositiveButton(R.string.resign_button, (dialog, id) -> {
                resignTask.execute((Void) null);
                dialog.dismiss();
            });
        } else {
            builder.setTitle(getString(R.string.cancel_confirm_title, game.getOpponentName()));
            builder.setPositiveButton(R.string.ask_to_cancel, (dialog, id) -> {
                cancelTask.execute((Void) null);
                dialog.dismiss();
            });
        }
        builder.setNegativeButton(R.string.keep_playing, (dialog, id) -> dialog.dismiss());
        final android.app.AlertDialog dialog = builder.show();
    }

    public void setRegularSubmitListener() {
        Button button = findViewById(R.id.submitButton);
        if (button != null) {
            if (game.isGo() && !game.isGoMarkStones()) {
                button.setText(R.string.pass);
            } else {
                button.setText(R.string.submit);
            }
            button.setOnClickListener(v -> {
                if (!game.isActive()) {
                    Toast.makeText(BoardActivity.this, getString(R.string.not_your_turn),
                            Toast.LENGTH_LONG).show();
                    return;
                }
                String moves = "";
                String renjuAction = null;
                if (game.isRenju() && board.renjuOfferMode) {
                    // move-4 decline OR post-take-over BRANCH: a single Branch-A stone (n==1, in the
                    // 9x9 centre) or a full Branch-B set of ten offers (n==10), submitted as one
                    // `move`; the server infers the branch from the count. Submit is gated ENABLED
                    // only at a complete, valid count (BoardView.styleRenjuSubmit), so the old
                    // count/box/offer-set validation toasts are unreachable and removed.
                    java.util.List<Integer> picks = board.renjuPicks;
                    int n = (picks == null) ? 0 : picks.size();
                    if (n != 1 && n != 10) {
                        return; // guarded: submit is disabled until a valid count
                    }
                    StringBuilder sb = new StringBuilder();
                    for (int k = 0; k < picks.size(); k++) { if (k > 0) sb.append(','); sb.append(picks.get(k)); }
                    moves = sb.toString();
                    renjuAction = "move";
                } else if (game.isRenju() && "SWAP".equals(game.renjuPhase)) {
                    // decline + place a single stone in one `move`: windows 1-3 (next stone) and
                    // move-4 "Don't swap" (Branch A, your 5th stone constrained to the 9x9).
                    if (board.playedMove == -1) {
                        Toast.makeText(BoardActivity.this, getString(R.string.no_momve_played_yet),
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    moves = "" + board.playedMove;
                    renjuAction = "move";
                } else if (game.isRenju() && ("MOVE".equals(game.renjuPhase)
                        || "COMPLETE".equals(game.renjuPhase))) {
                    // COMPLETE (regular renju play) submits a staged stone exactly like MOVE:
                    // a plain move, renjuAction null. PASS (move 225) has its own button path.
                    if (board.playedMove == -1) {
                        Toast.makeText(BoardActivity.this, getString(R.string.no_momve_played_yet),
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    moves = "" + board.playedMove; // plain move, renjuAction stays null
                } else if (game.isRenju() && "SELECTION".equals(game.renjuPhase)) {
                    // atomic 2-stone select: chosen offered black 5th + a white 6th. Submit is
                    // enabled only once both are chosen, so the old "select two" toast is removed.
                    java.util.List<Integer> sel = board.renjuSelection;
                    if (sel == null || sel.size() != 2) {
                        return; // guarded: submit is disabled until both stones are chosen
                    }
                    moves = sel.get(0) + "," + sel.get(1);
                    renjuAction = "select";
                } else if (game.isConnect6()) {
                    if (board.connect6Move1 > -1 && board.playedMove > -1 && board.connect6Move1 != board.playedMove) {
                        moves = "" + board.connect6Move1 + "," + board.playedMove;
                    } else {
                        Toast.makeText(BoardActivity.this, getString(R.string.c6_needs_2_moves),
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                } else if (game.isDPente() && game.getMovesList().isEmpty()) {
                    if (board.dPenteMove1 == -1 || board.dPenteMove2 == -1 || board.dPenteMove3 == -1 || board.dPenteMove4 == -1 ||
                            board.dPenteMove1 == board.dPenteMove2 || board.dPenteMove1 == board.dPenteMove3 || board.dPenteMove1 == board.dPenteMove4
                            || board.dPenteMove3 == board.dPenteMove2 || board.dPenteMove4 == board.dPenteMove2 || board.dPenteMove3 == board.dPenteMove4) {
                        Toast.makeText(BoardActivity.this, getString(R.string.dpente_needs_4_moves),
                                Toast.LENGTH_LONG).show();
                        return;
                    } else {
                        moves = "" + board.dPenteMove1 + "," + board.dPenteMove2 + "," + board.dPenteMove3 + "," + board.dPenteMove4;
                    }
                } else if (game.isSwap2() && game.getMovesList().isEmpty()) {
                    if (board.swap2Move1 == -1 || board.swap2Move2 == -1 || board.swap2Move3 == -1 ||
                            board.swap2Move1 == board.swap2Move2 || board.swap2Move1 == board.swap2Move3
                            || board.swap2Move3 == board.swap2Move2) {
                        Toast.makeText(BoardActivity.this, getString(R.string.swap2_needs_3_moves),
                                Toast.LENGTH_LONG).show();
                        return;
                    } else {
                        moves = "" + board.swap2Move1 + "," + board.swap2Move2 + "," + board.swap2Move3;
                    }
                } else if (game.isSwap2() && game.swap2Choice) {
                    if (board.swap2WillPass) {
                        if (board.swap2Move1 == -1 || board.swap2Move2 == -1 || board.swap2Move1 == board.swap2Move2) {
                            Toast.makeText(BoardActivity.this, getString(R.string.swap2_pass_needs_2_moves),
                                    Toast.LENGTH_LONG).show();
                            return;
                        } else {
                            moves = "2," + board.swap2Move1 + "," + board.swap2Move2;
                        }
                    } else {
                        if (board.playedMove == -1) {
                            Toast.makeText(BoardActivity.this, getString(R.string.no_momve_played_yet),
                                    Toast.LENGTH_LONG).show();
                            return;
                        } else {
                            moves = "1," + board.playedMove;
                        }
                    }
                } else if (game.isDPente() && game.dPenteChoice) {
                    if (board.playedMove == -1) {
                        Toast.makeText(BoardActivity.this, getString(R.string.no_momve_played_yet),
                                Toast.LENGTH_LONG).show();
                        return;
                    } else {
                        moves = "1," + board.playedMove;
                    }
                } else if (game.isGoMarkStones() && game.isGo()) {
                    moves = "" + (game.getGridSize() * game.getGridSize());
                    for (int move : game.getGoDeadStonesByPlayer().get(1)) {
                        moves = move + "," + moves;
                    }
                    for (int move : game.getGoDeadStonesByPlayer().get(2)) {
                        moves = move + "," + moves;
                    }
                } else if (board.playedMove == -1 && game.isGo()) {
                    moves = "" + (game.getGridSize() * game.getGridSize());
                } else if (board.playedMove == -1) {
                    Toast.makeText(BoardActivity.this, getString(R.string.no_momve_played_yet),
                            Toast.LENGTH_LONG).show();
                    return;
                } else {
                    moves = "" + board.playedMove;
                }

                // The renju staging is cleared only once the server has the move, so a failed
                // send keeps the picks. The draw offer is one-shot: consumed by the move just
                // sent, then the DRAW? tint is resynced so the next move does not re-offer.
                sendMove(moves, ((EditText) messageView.findViewById(R.id.messageInput)).getText().toString(), renjuAction, renjuDrawArmed, false, () -> {
                    board.renjuBoxRadius = 0;
                    board.renjuOfferMode = false;
                    board.renjuPicks = null;
                    board.renjuSelection = null;
                    renjuDrawArmed = false;
                    updateRenjuTbButtons();
                });
            });
        }
    }

    /**
     * Submits a move and keeps the board open until the server answers. On success: onSuccess
     * runs, then the board closes, or reloads when stay-with-game is on and alwaysClose is false.
     * On a rejection: the server's text is shown and the game reloaded. On a network failure:
     * the server is asked whether the move landed before Retry is offered.
     */
    public void sendMove(String moves, String message, String renjuAction, boolean drawOffer, boolean alwaysClose, Runnable onSuccess) {
        setSending(true);
        game.submitMove(moves, message, renjuAction, drawOffer, result -> {
            if (isFinishing() || isDestroyed()) return;
            if (result.isOk()) {
                submitSucceeded(alwaysClose, onSuccess);
            } else if (result.kind == ServerReply.Kind.REJECTED) {
                setSending(false);
                String text = result.serverText != null ? result.serverText : getString(R.string.err_other);
                new AlertDialog.Builder(this).setTitle(R.string.move_rejected_title).setMessage(text)
                        .setPositiveButton(android.R.string.ok, null).show();
                game.setmGameJson(null);          // server truth wins: reload what the server has
                game.parseGame(board);
            } else {
                // Network failure: the move may still have been applied. Ask the server before offering Retry.
                verifyThenOffer(moves, message, renjuAction, drawOffer, alwaysClose, onSuccess, result.error);
            }
        });
    }

    private void verifyThenOffer(String moves, String message, String renjuAction, boolean drawOffer,
                                 boolean alwaysClose, Runnable onSuccess, Throwable error) {
        setSending(true);                       // stays "Sending…" while checking
        game.checkMoveApplied(applied -> {
            if (isFinishing() || isDestroyed()) return;
            if (Boolean.TRUE.equals(applied)) {  // the server already has it: success, no duplicate send
                submitSucceeded(alwaysClose, onSuccess);
                return;
            }
            setSending(false);
            Runnable giveUp = () -> {
                if (alwaysClose) {               // no staged stone on these paths: show the server's phase again (Go dialog, swap buttons)
                    game.setmGameJson(null);
                    game.parseGame(board);
                }                                // regular submit: staged stone, renju picks, draw toggle and message stay untouched
            };
            new AlertDialog.Builder(this).setTitle(R.string.move_not_sent_title)
                    .setMessage(getString(NetErrors.messageRes(error)))
                    .setPositiveButton(R.string.retry, (d, w) -> {
                        if (applied == null) {       // state unknown: check again before re-sending
                            verifyThenOffer(moves, message, renjuAction, drawOffer, alwaysClose, onSuccess, error);
                        } else {                     // FALSE: the server definitely does not have it
                            sendMove(moves, message, renjuAction, drawOffer, alwaysClose, onSuccess);
                        }
                    })
                    .setNegativeButton(android.R.string.cancel, (d, w) -> giveUp.run())
                    .setOnCancelListener(d -> giveUp.run())
                    .show();
        });
    }

    private void submitSucceeded(boolean alwaysClose, Runnable onSuccess) {
        setSending(false);
        NotificationAsk.markPending(this);   // X1: a sent move is when "your move" alerts start to matter
        if (onSuccess != null) onSuccess.run();
        ((EditText) messageView.findViewById(R.id.messageInput)).setText("");
        if (!alwaysClose && PrefUtils.getBooleanFromPrefs(this, PrefUtils.PREFS_STAYWITHGAME_KEY, false)) {
            game.setmGameJson(null);
            game.parseGame(board);
            ((Button) findViewById(R.id.submitButton)).setText(getString(R.string.submit));
        } else {
            finish();
        }
    }

    // Submit button label saved by setSending(true), restored by setSending(false); null when not sending.
    private CharSequence labelBeforeSending;

    /** Locks the submit controls and the board while a move is in flight. */
    private void setSending(boolean sending) {
        int[] ids = {R.id.submitButton, R.id.renjuPassButton, R.id.renjuDrawButton,
                R.id.playAsWhiteButton, R.id.playAsBlackButton, R.id.swap2PassButton};
        for (int id : ids) {
            View v = findViewById(id);
            if (v != null) v.setEnabled(!sending);
        }
        Button submit = findViewById(R.id.submitButton);
        if (submit != null) {
            if (sending) {
                if (labelBeforeSending == null) labelBeforeSending = submit.getText();
                submit.setText(R.string.sending);
            } else if (labelBeforeSending != null) {
                submit.setText(labelBeforeSending);
                labelBeforeSending = null;
            }
        }
        board.inputLocked = sending;
        board.invalidate(); // on unlock, lets the renju submit styling re-grey an incomplete pick set
    }

    //This is the handler that will manager to process the broadcast intent
    private final BroadcastReceiver mMessageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {

            // Extract data included in the Intent
            String message = intent.getStringExtra("gameID");
            if (game.getGameID().equals(message)) {
                game.setmGameJson(null);
                game.parseGame(board);
            }
//            System.out.println("gameID = " +message + ".");
//            System.out.println("gameIDhere = " +game.getGameID() + ".");
        }
    };


    /** Move navigation is ignored while a swap2 / dPente choice or Go stone marking is in progress (as on iOS). */
    private boolean navBlocked() {
        return (game.swap2Choice && swap2Picks() <= 0) || game.dPenteChoice || game.isGoMarkStones();
    }

    private void navBack() {
        if (navBlocked()) return;
        goBack();
    }

    private void navForward() {
        if (navBlocked()) return;
        goForward();
    }

    /** Long-press back: clears a pending Connect6/dPente stone like goBack, then jumps to the same floor goBack stops at. */
    private void navFirst() {
        if (navBlocked() || game.getMovesList() == null) return;
        if (game.isDPente() && game.getMovesList().isEmpty()) {
            for (int i = 0; i < 4; i++) goBack(); // one pending pick per call
            return;
        }
        if (swap2Picks() > 0 || renjuPickCount() > 0) {
            while (swap2Picks() > 0 || renjuPickCount() > 0) goBack(); // one pending pick per call
            return;
        }
        BackNavigation.Action action = backAction();
        if (action == BackNavigation.Action.CLEAR_CONNECT6) {
            board.connect6Move1 = -1;
        }
        if (action == BackNavigation.Action.CLEAR_CONNECT6 || action == BackNavigation.Action.CLEAR_PLACED_STONE) {
            clearPlacedStone();
        }
        if (game.getUntilMove() > 1) {
            game.setUntilMove(1);
            game.replayGameUntilMove(board);
            board.setReplayed(false);
        }
        afterBack();
    }

    /** Long-press forward: one jump to the last position, with goForward's side effects. */
    private void navLast() {
        if (navBlocked() || game.getMovesList() == null) return;
        if (game.getUntilMove() < game.getMovesList().size()) {
            game.setUntilMove(game.getMovesList().size());
            game.replayGameUntilMove(board);
            board.setReplayed(false);
        }
        afterForward();
    }

    public void goBack() {
        String str;
        BackNavigation.Action action = backAction();
        if (action == BackNavigation.Action.CLEAR_CONNECT6) {
            board.connect6Move1 = -1;
            clearPlacedStone(); // also drops the staged stone(s) from the board and the submit label
            board.invalidate();
            return;
        } else if (action == BackNavigation.Action.CLEAR_PLACED_STONE) {
            clearPlacedStone();
            board.invalidate();
            return;
        } else if (action == BackNavigation.Action.CLEAR_DPENTE_PICK) {
            if (board.dPenteMove4 > -1) {
                board.dPenteMove4 = -1;
                str = getString(R.string.submit) + ": " + coordinateLetters[board.dPenteMove1 % 19] + "" + (19 - (board.dPenteMove1 / 19)) +
                        "-" + coordinateLetters[board.dPenteMove2 % 19] + "" + (19 - (board.dPenteMove2 / 19)) +
                        "-" + coordinateLetters[board.dPenteMove3 % 19] + "" + (19 - (board.dPenteMove3 / 19)) +
                        "-...";
                ((Button) findViewById(R.id.submitButton)).setText(str);
            } else if (board.dPenteMove3 > -1) {
                board.dPenteMove3 = -1;
                str = getString(R.string.submit) + ": " + coordinateLetters[board.dPenteMove1 % 19] + "" + (19 - (board.dPenteMove1 / 19)) +
                        "-" + coordinateLetters[board.dPenteMove2 % 19] + "" + (19 - (board.dPenteMove2 / 19)) +
                        "-...";
                ((Button) findViewById(R.id.submitButton)).setText(str);
            } else if (board.dPenteMove2 > -1) {
                board.dPenteMove2 = -1;
                str = getString(R.string.submit) + ": " + coordinateLetters[board.dPenteMove1 % 19] + "" + (19 - (board.dPenteMove1 / 19)) +
                        "-...";
                ((Button) findViewById(R.id.submitButton)).setText(str);
            } else if (board.dPenteMove1 > -1) {
                board.dPenteMove1 = -1;
                ((Button) findViewById(R.id.submitButton)).setText(getString(R.string.submit));
            }
            board.invalidate();
            return;
        } else if (action == BackNavigation.Action.CLEAR_SWAP2_PICK) {
            clearSwap2Pick();
            return;
        } else if (action == BackNavigation.Action.CLEAR_RENJU_SELECTION_PICK) {
            clearRenjuSelectionPick();
            return;
        } else if (action == BackNavigation.Action.CLEAR_RENJU_OFFER_PICK) {
            board.renjuPicks.remove(board.renjuPicks.size() - 1);
            board.playedMove = -1;
            board.renjuCandidates = board.renjuPicks;
            board.invalidate(); // onDraw restyles the submit count
            return;
        } else if (game.getUntilMove() > 1) {
            if (game.isConnect6()) {
                game.setUntilMove(game.getUntilMove() - 2);
            } else {
                game.setUntilMove(game.getUntilMove() - 1);
            }
            game.replayGameUntilMove(board);
            board.setReplayed(false);
        }
        afterBack();
    }

    private BackNavigation.Action backAction() {
        java.util.List<Integer> ml = game.getMovesList();
        boolean empty = ml == null || ml.isEmpty();
        return BackNavigation.decide(game.isConnect6(), board.connect6Move1, game.isDPente(),
                empty, board.playedMove, swap2Picks(), renjuSelectionPicks(), renjuOfferPicks());
    }

    /** swap2 opening picks so far, or -1 when not in a swap2 opening (empty list, or the 2-stone pass). */
    private int swap2Picks() {
        java.util.List<Integer> ml = game.getMovesList();
        boolean empty = ml == null || ml.isEmpty();
        if (!game.isSwap2() || !(empty || (ml.size() == 3 && board.swap2WillPass))) return -1;
        return (board.swap2Move1 > -1 ? 1 : 0) + (board.swap2Move2 > -1 ? 1 : 0) + (board.swap2Move3 > -1 ? 1 : 0);
    }

    /** Renju SELECTION stones picked so far, or -1 outside SELECTION. */
    private int renjuSelectionPicks() {
        if (!game.isRenju() || !"SELECTION".equals(game.renjuPhase)) return -1;
        return board.renjuSelection == null ? 0 : board.renjuSelection.size();
    }

    /** Renju OFFERS picked so far, or -1 outside offer mode. */
    private int renjuOfferPicks() {
        if (!game.isRenju() || !board.renjuOfferMode) return -1;
        return board.renjuPicks == null ? 0 : board.renjuPicks.size();
    }

    private int renjuPickCount() {
        return Math.max(0, renjuSelectionPicks()) + Math.max(0, renjuOfferPicks());
    }

    /** Removes the last swap2 pick and restores the submit label and (pass case) the staged stone. */
    private void clearSwap2Pick() {
        int gs = game.getGridSize();
        if (board.swap2Move3 > -1) board.swap2Move3 = -1;
        else if (board.swap2Move2 > -1) board.swap2Move2 = -1;
        else board.swap2Move1 = -1;
        String str = getString(R.string.submit);
        if (board.swap2Move1 > -1) {
            str += ": " + coordinateLetters[board.swap2Move1 % gs] + (gs - (board.swap2Move1 / gs));
            if (board.swap2Move2 > -1) {
                str += "-" + coordinateLetters[board.swap2Move2 % gs] + (gs - (board.swap2Move2 / gs));
            } else {
                str += "-...";
            }
        }
        ((Button) findViewById(R.id.submitButton)).setText(str);
        board.playedMove = -1;
        if (game.getMovesList().size() == 3 && board.swap2WillPass) {
            // the 2-stone pass draws its first pick into the replayed position
            game.replayGameUntilMove(board);
            if (board.swap2Move1 > -1) {
                game.replayGame((byte) (board.swap2Move1 / 19), (byte) (board.swap2Move1 % 19), board, (byte) 255, (byte) 255);
            }
            board.setReplayed(false);
        }
        board.invalidate();
    }

    /** Removes the last Renju SELECTION stone (6th, else 5th) and rebuilds the position as the tap handler would. */
    private void clearRenjuSelectionPick() {
        board.renjuSelection.remove(board.renjuSelection.size() - 1);
        board.playedMove = -1;
        game.setUntilMove(game.getMovesList().size());
        game.replayGameUntilMove(board); // drops the 6th (and the 5th) from the snapshot
        board.setReplayed(false);
        if (board.renjuSelection.size() == 1) {
            int m5 = board.renjuSelection.get(0);
            int gs = game.getGridSize();
            game.getState().board[m5 / gs][m5 % gs] = 2; // black 5th as a live stone
        } // else: onDraw re-applies the offers mask and candidates
        board.invalidate(); // onDraw restyles the submit label/state
    }

    /** Drops the staged (placed, unsubmitted) stone and shows the latest position again. */
    private void clearPlacedStone() {
        board.playedMove = -1;
        if (game.getMovesList() != null) {
            game.setUntilMove(game.getMovesList().size());
            game.replayGameUntilMove(board);
        }
        board.setReplayed(false);
        ((Button) findViewById(R.id.submitButton)).setText(game.isGo() && !game.isGoMarkStones()
                ? R.string.pass : R.string.submit);
        board.invalidate();
    }

    private void afterBack() {
        ((Button) findViewById(R.id.submitButton)).setText(getString(R.string.submit));
//                ((TextView) findViewById(R.id.capturesLabel)).setText("\u2B24 x " + game.getState().blackCaptures + "\n\u25EF x " + game.getState().whiteCaptures);
        board.playedMove = -1;

        if (game.messages != null && game.messages.get(game.getUntilMove()) != null) {
            messageIcon.startAnimation(rotation);
        } else {
            messageIcon.clearAnimation();
        }
    }

    public void goForward() {
        if (game.getMovesList() == null) {
            return;
        }
        if (game.getUntilMove() < game.getMovesList().size()) {
            if (game.isConnect6()) {
                game.setUntilMove(game.getUntilMove() + 2);
            } else {
                game.setUntilMove(game.getUntilMove() + 1);
            }
            game.replayGameUntilMove(board);
            board.setReplayed(false);
//                    ((TextView) findViewById(R.id.capturesLabel)).setText("\u2B24 x " + game.getState().blackCaptures + "\n\u25EF x " + game.getState().whiteCaptures);
        }
        afterForward();
    }

    private void afterForward() {
        if (game.messages.get(game.getUntilMove()) != null) {
            messageIcon.startAnimation(rotation);
        } else {
            messageIcon.clearAnimation();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ContextCompat.registerReceiver((BoardActivity.this), mMessageReceiver, new IntentFilter("unique_name_computer"), ContextCompat.RECEIVER_NOT_EXPORTED);
        MyApplication.activityResumed(this);
        if (game != null && game.getGameID() != null) {
            // This game's moves now refresh the board in place, so it needs no system notification.
            MyApplication.setVisibleGameId(game.getGameID());
            NotificationManagerCompat.from(this).cancel(
                    NotificationRouting.notificationId(NotificationRouting.Type.MOVE, game.getGameID()));
        }
        probeNotes();
    }

    @Override
    protected void onPause() {
        super.onPause();
        MyApplication.setVisibleGameId(null);
        MyApplication.activityPaused();
        (BoardActivity.this).unregisterReceiver(mMessageReceiver);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        super.onCreateOptionsMenu(menu);
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.boardview_menu, menu);
        messageIcon.setOnClickListener(v -> {
            messageIcon.clearAnimation();
            if (game != null && game.messages != null && game.messages.get(game.getUntilMove()) != null) {
                ((TextView) messageView.findViewById(R.id.opponentMessage)).setText(game.messages.get(game.getUntilMove()));
            } else if (!game.isActive()) {
                return;
            }
            DisplayMetrics metrics = getResources().getDisplayMetrics();
            Point size = new Point(metrics.widthPixels, metrics.heightPixels);
//                messageView.setBackgroundColor(Color.WHITE);
            if (!game.isActive() || game.getUntilMove() < game.getMovesList().size()) {
                messageView.findViewById(R.id.messageInput).setVisibility(View.GONE);
            }
            initializeMessageView();
        });
        menu.findItem(R.id.action_new_message).setActionView(messageIcon);

        MenuItem item = menu.findItem(R.id.action_lock);
        boolean staywithgame = PrefUtils.getBooleanFromPrefs(BoardActivity.this, PrefUtils.PREFS_STAYWITHGAME_KEY, false);
        if (staywithgame) {
            item.setIcon(R.drawable.ic_action_lock_closed);
        } else {
            item.setIcon(R.drawable.ic_action_lock_open);
        }
        ColorStateList tintList = Helpers.tintList(this);
        item.setIconTintList(tintList);
        item = menu.findItem(R.id.action_cancel_resign);
        item.setIconTintList(tintList);
        item = menu.findItem(R.id.go_territory);
        item.setIconTintList(tintList);
        item = menu.findItem(R.id.action_new_message);
        item.setIconTintList(tintList);

//        item = menu.findItem(R.id.go_territory);
//        if (!game.isGo()) {
//            item.setVisible(false);
//        } else {
//            item.setVisible(true);
//        }
        return true;
    }

    private void initializeMessageView() {
        if (messageWindow == null) {
            AlertDialog.Builder helpBuilder = new AlertDialog.Builder(this);
//            helpBuilder.setTitle(getString(R.string.table_settings));
            helpBuilder.setView(messageView);
            messageWindow = helpBuilder.create();
            messageWindow.setCanceledOnTouchOutside(true);
        }
        messageWindow.show();
    }


    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem item = menu.findItem(R.id.go_territory);
        item.setVisible(game.isGo());
        MenuItem notes = menu.findItem(R.id.action_notes);
        notes.setVisible(game.isViewerSeated() && notesProbe != null);
        boolean hasNote = TbNotes.hasNote(notesProbe);
        notes.setIconTintList(hasNote
                ? ColorStateList.valueOf(ContextCompat.getColor(this, R.color.orangeDash))
                : Helpers.tintList(this));
        notes.setContentDescription(getString(hasNote ? R.string.notes_has_note : R.string.notes_title));
        return super.onPrepareOptionsMenu(menu);
    }

    public Game getGame() {
        return game;
    }

    public void setGame(Game game) {
        this.game = game;
    }

    private String msg() {
        return ((EditText) messageView.findViewById(R.id.messageInput)).getText().toString();
    }

    /**
     * Drives the turn-based renju PASS / DRAW? buttons and surfaces any live draw offer.
     * Called from BoardView.onDraw on every render of a renju game (poll refresh and stone-staging
     * both invalidate; BoardView guards the call on game.isRenju()), and again right after a
     * submit. PASS shows only in COMPLETE when no stone is staged; DRAW? shows in COMPLETE
     * regardless; SUBMIT enable/disable stays owned by styleRenjuSubmit.
     */
    void updateRenjuTbButtons() {
        if (game == null || board == null) return;
        Button renjuPass = findViewById(R.id.renjuPassButton);
        Button renjuDraw = findViewById(R.id.renjuDrawButton);
        boolean renjuComplete = game.isRenju() && "COMPLETE".equals(game.renjuPhase)
                && game.isActive();
        boolean staged = board.playedMove > -1;
        if (renjuPass != null) {
            renjuPass.setVisibility(renjuComplete && !staged ? View.VISIBLE : View.GONE);
        }
        if (renjuDraw != null) {
            renjuDraw.setVisibility(renjuComplete ? View.VISIBLE : View.GONE);
            // Armed is carried as the view's selected state; res/color/renju_draw_tint.xml maps that
            // to the green backgroundTint and picks up the values-night variant on its own. The old
            // runtime colour filter took the tint through an `armed ? int : null` ternary, which
            // types as Integer and unboxes to int -- that is what crashed 2.11.10 on the disarm path.
            renjuDraw.setSelected(renjuDrawArmed);
        }
        handleDrawOffer();
    }

    /**
     * A pending draw offer surfaces exactly once: as a bottom chooser when it is my turn to
     * respond (opponent offered), or as a long "pending" toast when I offered and am waiting.
     * The guard flags reset when the offer clears so the next offer surfaces again.
     */
    private void handleDrawOffer() {
        if (game == null || !game.isDrawOffered()) {
            drawDialogShown = false;
            drawPendingToastShown = false;
            return;
        }
        if (game.isActive()) {
            if (!drawDialogShown) {
                drawDialogShown = true;
                // Defer off the draw pass — showing a dialog mid-onDraw is unsafe.
                new android.os.Handler(android.os.Looper.getMainLooper()).post(this::showDrawOfferDialog);
            }
        } else if (!drawPendingToastShown) {
            drawPendingToastShown = true;
            Toast.makeText(this, getString(R.string.draw_offer_pending), Toast.LENGTH_LONG).show();
        }
    }

    private void showDrawOfferDialog() {
        if (isFinishing() || game == null || !game.isDrawOffered() || !game.isActive()) return;
        AlertDialog.Builder builder = new AlertDialog.Builder(BoardActivity.this);
        builder.setTitle(getString(R.string.offers_draw, game.getOpponentName()));
        String[] options = {getString(R.string.accept), getString(R.string.dismiss)};
        builder.setItems(options, (dialog, which) -> {
            if (which == 0) {
                new AcceptDrawTask(game.getGameID()).execute((Void) null);
            }
            // dismiss (or playing a move) declines — no-op.
        });
        builder.show();
    }

    public class ResignTask extends BackgroundTask<Void, Boolean> {

        private final String gid;

        ResignTask(String gid) {
            this.gid = gid;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
                String urlParameters = "gid=" + gid + "&command=resign&mobile=";
                AuthedHttp.Reply reply = AuthedHttp.shared().postForm("/gameServer/tb/resign", urlParameters);
                System.out.println(reply.body);

            } catch (IOException e1) {
                e1.printStackTrace();
                return false;
            }

            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {
            if (success) {
                finish();
            }
        }

        @Override
        protected void onCancelled() {
        }
    }

    // Mirrors ResignTask's POST scaffold, but hits the TB game endpoint with command=acceptDraw
    // (MoveServlet routes acceptDraw there, not the resign servlet). Server validates the pending
    // offer; on success we re-poll so the board reflects the now-drawn game.
    public class AcceptDrawTask extends BackgroundTask<Void, Boolean> {

        private final String gid;

        AcceptDrawTask(String gid) {
            this.gid = gid;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
                String urlParameters = "gid=" + gid + "&command=acceptDraw&mobile=";
                AuthedHttp.Reply reply = AuthedHttp.shared().postForm("/gameServer/tb/game", urlParameters);
                System.out.println(reply.body);

            } catch (IOException e1) {
                e1.printStackTrace();
                return false;
            }

            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {
            if (success) {
                game.setmGameJson(null);
                game.parseGame(board);
            }
        }

        @Override
        protected void onCancelled() {
        }
    }

    public class CancelTask extends BackgroundTask<Void, Boolean> {

        private final String sid;

        CancelTask(String sid) {
            this.sid = sid;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
                String urlParameters = "sid=" + sid + "&command=request&mobile=";
                AuthedHttp.Reply reply = AuthedHttp.shared().postForm("/gameServer/tb/cancel", urlParameters);
                System.out.println(reply.body);

                if (reply.body.contains("Error: Cancel request already exists.")) {
                    return false;
                }

            } catch (IOException e1) {
                e1.printStackTrace();
                return false;
            }

            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {
            if (success) {
                finish();
            } else {
                Toast.makeText(BoardActivity.this, getString(R.string.waiting_for_cancel_reply, game.getOpponentName()),
                        Toast.LENGTH_LONG).show();
            }
        }

        @Override
        protected void onCancelled() {
        }
    }


    private TbNotes.Note notesProbe;
    private int notesProbeSeq;

    /** Loads the viewer's note to decide whether the notes menu item shows. */
    public void probeNotes() {
        if (game == null || !game.isViewerSeated()) {
            notesProbe = null;
            notesProbeSeq++;
            invalidateOptionsMenu();
            return;
        }
        final int seq = ++notesProbeSeq;
        final String gid = game.getGameID();
        new BackgroundTask<Void, TbNotes.Note>() {
            @Override
            protected TbNotes.Note doInBackground(Void... params) {
                return TbNotesClient.load(gid);
            }

            @Override
            protected void onPostExecute(TbNotes.Note note) {
                if (seq != notesProbeSeq || isFinishing() || isDestroyed()) {
                    return;
                }
                notesProbe = note;
                invalidateOptionsMenu();
            }
        }.execute();
    }

    private void openNotes() {
        if (notesProbe == null) {
            return;
        }
        if (TbNotes.entry(notesProbe) == TbNotes.Entry.SUBSCRIBE_PROMPT) {
            TbNotesPrompt.showSubscribersOnly(BoardActivity.this, false);
        } else {
            Intent intent = new Intent(BoardActivity.this, TbNotesActivity.class);
            intent.putExtra(TbNotesActivity.EXTRA_GID, game.getGameID());
            startActivity(intent);
        }
    }
}
