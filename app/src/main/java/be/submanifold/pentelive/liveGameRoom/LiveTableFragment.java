package be.submanifold.pentelive.liveGameRoom;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.text.InputType;
import android.text.method.LinkMovementMethod;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ExpandableListView;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Timer;

import be.submanifold.pente.rules.RenjuLiveState;

import be.submanifold.pentelive.Helpers;
import be.submanifold.pentelive.InviteAIActivity;
import be.submanifold.pentelive.NameEffects;
import be.submanifold.pentelive.PentePlayer;
import be.submanifold.pentelive.PrefUtils;
import be.submanifold.pentelive.R;


/**
 * A simple {@link Fragment} subclass.
 * Activities that contain this fragment must implement the
 * {@link LiveTableFragment.OnFragmentInteractionListener} interface
 * to handle interaction events.
 * Use the {@link LiveTableFragment#newInstance} factory method to
 * create an instance of this fragment.
 */
public class LiveTableFragment extends Fragment {
    Table table = null;
    LiveBoardView board;
    Handler timerHandler = new Handler(Looper.getMainLooper());
    Runnable timerUpdater = new Runnable() {
        @Override
        public void run() {
            try {
                updateTimer();
            } finally {
                if (isAdded()) {
                    timerHandler.postDelayed(timerUpdater, 40);
                }
            }
        }
    };
    CountDownTimer countDownTimer = null;
    AlertDialog waitForPlayerReturnDialog = null;
    private AlertDialog renjuDialog = null;
    private AlertDialog opponentUnavailableDialog = null;
    private boolean renjuFirstMoveSent = false;

    TextView p1Name, p2Name, p1Timer, p2Timer, settingsText,
            tableTextView, capturesTextView, gameNameView;
    LinearLayout p1Layout, p2Layout;
    Button playButton;
    private LinearLayout renjuActionLayout;
    private Button renjuPassButton, renjuDrawButton;
    private boolean drawArmed = false;
    private String me = "";
    LiveGameRoomActivity activity;
    View settingsView = null;
    TextView timedChoice, ratedChoice, privateChoice;
    EditText initialMinutesView, incrementalSecondsView;
    Spinner gameSpinner;
    AlertDialog tableSettingsWindow;

    public boolean isArenaTable = false;
    private ArenaRequestListModel arenaModel;
    private ArenaJoinRequestAdapter arenaAdapter;
    private AlertDialog arenaRequestDialog;
    private RecyclerView arenaList;
    private ProgressBar arenaFreezeSpinner;

    public void setArena(boolean isArena) {
        this.isArenaTable = isArena;
        if (isArena && arenaModel == null) {
            // Created before the view: a snapshot that lands before onViewCreated is kept and shown then.
            arenaModel = new ArenaRequestListModel(new ArenaHandlerScheduler(), this::onArenaRequestsChanged);
        }
    }

    // the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
    private static final String ARG_PARAM1 = "param1";
    private static final String ARG_PARAM2 = "param2";

    private String mParam1;
    private String mParam2;

    private OnFragmentInteractionListener mListener;

    public LiveTableFragment() {
        // Required empty public constructor
    }

    /**
     * Use this factory method to create a new instance of
     * this fragment using the provided parameters.
     *
     * @param param1 Parameter 1.
     * @param param2 Parameter 2.
     * @return A new instance of fragment LiveTableFragment.
     */
    // TODO: Rename and change types and number of parameters
    public static LiveTableFragment newInstance(String param1, String param2) {
        LiveTableFragment fragment = new LiveTableFragment();
        Bundle args = new Bundle();
        args.putString(ARG_PARAM1, param1);
        args.putString(ARG_PARAM2, param2);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mParam1 = getArguments().getString(ARG_PARAM1);
            mParam2 = getArguments().getString(ARG_PARAM2);
        }
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        View view = inflater.inflate(R.layout.fragment_live_table, container, false);
        setHasOptionsMenu(true);
        return view;
    }

    @Override
    public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        registerBackHandler();
        Toolbar toolbar = getView().findViewById(R.id.toolbar);
//        toolbar.setTitle(getString(R.string.home));
        toolbar.inflateMenu(R.menu.live_table_menu);
        ColorStateList tintList = Helpers.tintList(getContext());
        Menu menu = toolbar.getMenu();
        MenuItem menuItem = menu.findItem(R.id.action_game);
        menuItem.setIconTintList(tintList);
        menuItem = menu.findItem(R.id.action_players);
        menuItem.setIconTintList(tintList);
        menuItem = menu.findItem(R.id.action_settings);
        menuItem.setIconTintList(tintList);
        if (isArenaTable) {
            menu.findItem(R.id.action_players).setVisible(false);
            menu.findItem(R.id.action_settings).setVisible(false);
        }

        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_players) {
                if (table.getOwner().equals(me)) {
                    final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
                    String[] options = {getString(R.string.show_table_players), getString(R.string.boot_player), getString(R.string.invite_player)};
                    builder.setItems(options, (dialog, which) -> {
                        switch (which) {
                            case 0:
                                showTablePlayers();
                                break;
                            case 1:
                                showBootablePlayers();
                                break;
                            case 2:
                                showInvitePlayers();
                                break;
                        }
                    });
                    builder.show();

                } else {
                    showTablePlayers();
                }
                return true;

            } else if (id == R.id.action_game) {
                if (table.isSeated(me) && table.getGameState().state == State.STARTED) {
                    showGameActions(table.currentPlayerName().equals(me));
                } else {
                    Toast.makeText(activity, getString(R.string.not_player),
                            Toast.LENGTH_LONG).show();
                }
                return true;

            } else if (id == R.id.action_settings) {
                if (table.getOwner().equals(me)) {
                    initializeSettingsView();
                } else {
                    Toast.makeText(activity, getString(R.string.not_owner),
                            Toast.LENGTH_LONG).show();
                }

                return true;

            } else {
                // If we got here, the user's action was not recognized.
                // Invoke the superclass to handle it.
                return false;

            }
        });

        activity = (LiveGameRoomActivity) getActivity();
        me = activity.getMe();
        if (isArenaTable) {
            arenaAdapter = new ArenaJoinRequestAdapter(
                    activity.getLayoutInflater(),
                    activity.tablesAndPlayers,
                    arenaModel,
                    activity::sendEvent,
                    me, table.getId(), table.getGame());
            arenaAdapter.render();
            if (table.getPlayers().size() <= 1) {
                showArenaJoinRequest();
            }
        }
        board = getView().findViewById(R.id.boardView);
        board.setTable(table, me);
        board.setFragment(this);
        p1Name = getView().findViewById(R.id.p1Name);
        p2Name = getView().findViewById(R.id.p2Name);
        p1Timer = getView().findViewById(R.id.p1Timer);
        p2Timer = getView().findViewById(R.id.p2Timer);
        settingsText = getView().findViewById(R.id.settingsText);
        playButton = getView().findViewById(R.id.playButton);
        tableTextView = getView().findViewById(R.id.tableTextView);
        capturesTextView = getView().findViewById(R.id.capturesView);
        gameNameView = getView().findViewById(R.id.gameNameView);
        capturesTextView.setText(table.getCapturesText(capturesTextView.getLineHeight()));
        playButton.setOnClickListener(view14 -> {
            if (playButton.getText().equals(getString(R.string.pass)) && table.isGo() && mListener != null) {
                int passMove = table.getGridSize() * table.getGridSize();
                mListener.sendEvent("{\"dsgMoveTableEvent\":{\"move\":" + passMove + ",\"moves\":[" + passMove + "],\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
            } else if (mListener != null && table.isSeated(me)) {
                mListener.sendEvent("{\"dsgPlayTableEvent\":{\"table\":" + table.getId() + ",\"time\":0}}");
                playButton.setVisibility(View.INVISIBLE);
            }
        });
        renjuActionLayout = getView().findViewById(R.id.renjuActionLayout);
        renjuPassButton = getView().findViewById(R.id.renjuPassButton);
        renjuDrawButton = getView().findViewById(R.id.renjuDrawButton);
        renjuPassButton.setOnClickListener(v -> {
            if (mListener != null && renjuPostOpeningMyTurn()) {
                int passMove = table.getGridSize() * table.getGridSize();
                mListener.sendEvent("{\"dsgMoveTableEvent\":{\"move\":" + passMove
                        + ",\"moves\":[" + passMove + "],\"player\":\"" + me
                        + "\",\"table\":" + table.getId()
                        + (drawArmed ? ",\"drawOffer\":true" : "")
                        + ",\"time\":0}}");
                setDrawArmed(false);
            }
        });
        renjuDrawButton.setOnClickListener(v -> {
            setDrawArmed(!drawArmed);
            if (drawArmed) {
                Toast.makeText(activity, getString(R.string.draw_offer_armed), Toast.LENGTH_LONG).show();
            }
        });
        p1Layout = getView().findViewById(R.id.p1Layout);
        p2Layout = getView().findViewById(R.id.p2Layout);
        p1Layout.setOnClickListener(view13 -> {
            if (mListener != null) {
                if (table.isSeated(me)) {
                    mListener.sendEvent("{\"dsgStandTableEvent\":{\"table\":" + table.getId() + ",\"time\":0}}");
                } else if (table.getSeats().get(1) == null) {
                    mListener.sendEvent("{\"dsgSitTableEvent\":{\"seat\":1,\"table\":" + table.getId() + ",\"time\":0}}");
                }
            }
        });
        p2Layout.setOnClickListener(view12 -> {
            if (mListener != null) {
                if (table.isSeated(me)) {
                    mListener.sendEvent("{\"dsgStandTableEvent\":{\"table\":" + table.getId() + ",\"time\":0}}");
                } else if (table.getSeats().get(2) == null) {
                    mListener.sendEvent("{\"dsgSitTableEvent\":{\"seat\":2,\"table\":" + table.getId() + ",\"time\":0}}");
                }
            }
        });
        tableTextView.setOnClickListener(view1 -> {
            AlertDialog.Builder builder = new AlertDialog.Builder(activity);
            final EditText input = new EditText(activity);
            input.setInputType(InputType.TYPE_CLASS_TEXT);
            if (activity.tablesAndPlayers.isKid()) {
                input.setHint(R.string.kid_chat_hint);
            }
            builder.setView(input);
            builder.setPositiveButton(activity.getString(R.string.send), (dialog, which) -> {
                String m_Text = input.getText().toString();
                if (!"".equals(m_Text)) {
                    String event = "{\"dsgTextTableEvent\":{\"text\":\"" + m_Text + "\",\"table\":" + table.getId() + ",\"time\":0}}";
                    if (mListener != null) {
                        mListener.sendEvent(event);
                    }
                }
            });
            AlertDialog dlg = builder.create();
            dlg.show();
            dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        });
        updateTable();
    }

    // Back handling must go through OnBackPressedDispatcher: once the app targets API 36
    // (predictive back) the BACK key event is no longer dispatched to view key
    // listeners, so leaving the table has to be driven from here instead.
    private void registerBackHandler() {
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (mListener != null) {
                            mListener.sendEvent("{\"dsgExitTableEvent\":{\"forced\":false,\"table\":" + table.getId() + ",\"booted\":false,\"time\":0}}");
                            return;
                        }

                        // No listener attached: defer to system default behavior.
                        setEnabled(false);
                        requireActivity().getOnBackPressedDispatcher().onBackPressed();
                        setEnabled(true);
                    }
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        getView().setFocusableInTouchMode(true);
        getView().requestFocus();
    }


    private void setSeatName(TextView seat, LivePlayer player) {
        View seats = (View) seat.getParent().getParent(); // one host, so changing seats does not replay
        NameEffects.setText(seats, seat, player.coloredNameString(seat.getLineHeight()),
                player.getName().length(), player.getNameEffect(), player.getName());
    }

    public void updateTable() {
        if (!isAdded()) return;
        LivePlayer player = table.getSeats().get(1);
        if (player == null) {
            p1Name.setText(getString(R.string.tap_to_sit));
        } else {
            setSeatName(p1Name, player);
        }
        player = table.getSeats().get(2);
        if (player == null) {
            p2Name.setText(getString(R.string.tap_to_sit));
        } else {
            setSeatName(p2Name, player);
        }
        // Both seats filled again (opponent returned) -> dismiss any disconnect/unavailable dialogs.
        if (table.getSeats().get(1) != null && table.getSeats().get(2) != null) {
            if (countDownTimer != null) {
                countDownTimer.cancel();
                countDownTimer = null;
            }
            if (waitForPlayerReturnDialog != null) {
                waitForPlayerReturnDialog.dismiss();
                waitForPlayerReturnDialog = null;
            }
            if (opponentUnavailableDialog != null) {
                opponentUnavailableDialog.dismiss();
                opponentUnavailableDialog = null;
            }
        }
        long initialMnts = table.getTimer().get("initialMinutes");
        long incrementalScnds = table.getTimer().get("incrementalSeconds");
        String ratedStr = "";
        if (table.isRated()) {
            ratedStr = getString(R.string.rated);
        } else {
            ratedStr = getString(R.string.notRated);
        }
        String timerStr = getString(R.string.no_timer);
        if (table.isTimed()) {
            timerStr = getString(R.string.timer) + ": " + initialMnts + "/" + incrementalScnds;
        }
        settingsText.setText(getString(R.string.two_lines, timerStr, ratedStr));
        synchronized (this) {
            Map<String, Long> timer1, timer2;
            timer1 = table.getGameState().timers.get(1);
            timer2 = table.getGameState().timers.get(2);
            long minutes = initialMnts;
            long seconds = incrementalScnds;
            long tenths = -1;
            if (timer1.get("millis") != null) {
                long millis1 = Math.max(0, timer1.get("millis"));
                minutes = millis1 / 1000 / 60;
                seconds = millis1 / 1000 % 60;
                if (minutes == 0 && seconds < 12) {
                    tenths = millis1 / 100 % 10;
                }
            }
            if (tenths > -1) {
                p1Timer.setText(String.format(java.util.Locale.US, "%d:%02d.%d", minutes, seconds, tenths));
            } else {
                p1Timer.setText(String.format(java.util.Locale.US, "%d:%02d", minutes, seconds));
            }
            minutes = initialMnts;
            seconds = incrementalScnds;
            tenths = -1;
            if (timer2.get("millis") != null) {
                long millis2 = Math.max(0, timer2.get("millis"));
                minutes = millis2 / 1000 / 60;
                seconds = millis2 / 1000 % 60;
                if (minutes == 0 && seconds < 12) {
                    tenths = millis2 / 100 % 10;
                }
            }
            if (tenths > -1) {
                p2Timer.setText(String.format(java.util.Locale.US, "%d:%02d.%d", minutes, seconds, tenths));
            } else {
                p2Timer.setText(String.format(java.util.Locale.US, "%d:%02d", minutes, seconds));
            }
        }
        capturesTextView.setText(table.getCapturesText(capturesTextView.getLineHeight()));

        if (table.getSeats().size() == 2 && table.isSeated(me) && (table.getGameState().state == State.NOTSTARTED || table.getGameState().state == State.HALFSET)) {
            playButton.setVisibility(View.VISIBLE);
            playButton.setText(getString(R.string.play));
        } else if (table.isGo() && table.getGameState().state == State.STARTED && table.isMyTurn(me)) {
            playButton.setVisibility(View.VISIBLE);
            playButton.setText(R.string.pass);
        } else {
            playButton.setVisibility(View.GONE);
        }
        updateRenjuActionButtons();
        if (table.gameHasCaptures()) {
            capturesTextView.setVisibility(View.VISIBLE);
        } else {
            capturesTextView.setVisibility(View.GONE);
        }
        gameNameView.setText(table.getGameName());
        board.setGridSize(table.getGridSize());
        board.invalidate();
    }

    public void addText(String text) {
        if (!isAdded()) return;
        String tableText = tableTextView.getText().toString();
        tableTextView.setText(getString(R.string.append_line, tableText, text));
        tableTextView.setMovementMethod(new ScrollingMovementMethod());
        tableTextView.setMovementMethod(LinkMovementMethod.getInstance());
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        if (context instanceof OnFragmentInteractionListener) {
            mListener = (OnFragmentInteractionListener) context;
        } else {
            throw new RuntimeException(context
                    + " must implement OnFragmentInteractionListener");
        }
    }

    @Override
    public void onDetach() {
        super.onDetach();
        mListener = null;
        timerHandler.removeCallbacks(timerUpdater);
    }

    /**
     * This interface must be implemented by activities that contain this
     * fragment to allow an interaction in this fragment to be communicated
     * to the activity and potentially other fragments contained in that
     * activity.
     * <p>
     * See the Android Training lesson <a href=
     * "http://developer.android.com/training/basics/fragments/communicating.html"
     * >Communicating with Other Fragments</a> for more information.
     */
    public interface OnFragmentInteractionListener {
        void sendEvent(String event);
    }

    public Table getTable() {
        return table;
    }

    public void setTable(Table table) {
        this.table = table;
    }

    public OnFragmentInteractionListener getListener() {
        return mListener;
    }

    public boolean isDrawArmed() {
        return drawArmed;
    }

    private void setDrawArmed(boolean armed) {
        drawArmed = armed;
        if (renjuDrawButton == null) return;
        // Armed is carried as the view's selected state; res/color/renju_draw_tint.xml maps that
        // to the green backgroundTint and picks up the values-night variant on its own. The old
        // runtime colour filter took the tint through an `armed ? int : null` ternary, which
        // types as Integer and unboxes to int -- that is what crashed 2.11.10 on the disarm path.
        renjuDrawButton.setSelected(armed);
    }

    /** Public disarm hook: LiveBoardView calls this after a stone move carried the armed offer. */
    public void clearDrawArmedAfterSend() {
        setDrawArmed(false);
    }

    private boolean renjuPostOpeningMyTurn() {
        return table.isRenju()
                && table.getGameState().state == State.STARTED
                && table.isMyTurn(me)
                && table.getGameState().renjuState.phase(table.getMoves().size())
                == RenjuLiveState.Phase.COMPLETE;
    }

    private void updateRenjuActionButtons() {
        if (renjuActionLayout == null) return;
        boolean show = renjuPostOpeningMyTurn();
        renjuActionLayout.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) {
            setDrawArmed(false); // renju action row hidden: disarm any pending draw offer
        }
    }


    public void addMove(int move) {
        if (!isAdded()) return;
        table.addMove(move);
        capturesTextView.setText(table.getCapturesText(capturesTextView.getLineHeight()));
        if (table.isDPente() && table.getMoves().size() == 4 && table.getGameState().dPenteState == DPenteState.NOCHOICE) {
            LivePlayer p2Player = table.getSeats().get(2);
            if (p2Player != null && p2Player.getName().equals(me)) {
                showDPenteChoice();
            }
        }
        if (table.swap2ChoiceWithPass() || table.swap2ChoiceWithoutPass()) {
            if (table.swap2ChoiceWithPass()) {
                LivePlayer p2Player = table.getSeats().get(2);
                if (p2Player != null && p2Player.getName().equals(me)) {
                    showSwap2Choice();
                }
            } else if (table.swap2ChoiceWithoutPass()) {
                LivePlayer p1Player = table.getSeats().get(1);
                if (p1Player != null && p1Player.getName().equals(me)) {
                    showSwap2Choice();
                }
            }
        }
        maybeRaiseRenjuChoice();
        if (table.isGo() && table.getGameState().state == State.STARTED && table.isMyTurn(me)) {
            playButton.setVisibility(View.VISIBLE);
            playButton.setText(R.string.pass);
        } else {
            playButton.setVisibility(View.GONE);
        }
        updateRenjuActionButtons();
        if (table.isGo() && (table.getGameState().goState == GoState.MARKSTONES || table.getGameState().goState == GoState.EVALUATESTONES)) {
            board.setGoTerritoryByPlayer(table.getTerritories());
            board.setGoDeadStonesByPlayer(table.getGoDeadStonesByPlayer());
        } else {
            board.clearGoStructures();
        }
        board.invalidate();
        showGoDialog();
    }

    public void addMoves(List<Integer> moves) {
        if (!isAdded()) return;
        table.addMoves(moves);
        capturesTextView.setText(table.getCapturesText(capturesTextView.getLineHeight()));
        if (table.isDPente() && table.getMoves().size() == 4 && table.getGameState().dPenteState == DPenteState.NOCHOICE) {
            LivePlayer p2Player = table.getSeats().get(2);
            if (p2Player != null && p2Player.getName().equals(me)) {
                showDPenteChoice();
            }
        }
        if (table.swap2ChoiceWithPass() || table.swap2ChoiceWithoutPass()) {
            if (table.swap2ChoiceWithPass()) {
                LivePlayer p2Player = table.getSeats().get(2);
                if (p2Player != null && p2Player.getName().equals(me)) {
                    showSwap2Choice();
                }
            } else if (table.swap2ChoiceWithoutPass()) {
                LivePlayer p1Player = table.getSeats().get(1);
                if (p1Player != null && p1Player.getName().equals(me)) {
                    showSwap2Choice();
                }
            }
        }
        maybeRaiseRenjuChoice();
        // Rejoin-only: the re-sent offer10 echo arrives BEFORE this bulk move list, so SELECTION
        // was never armed (phase was MOVE while moves was still empty). Arm it now from the
        // replayed state. addMove (incremental live play) doesn't reach this, so no double-arm.
        RenjuLiveState rs = table.getGameState().renjuState;
        int rn = table.getMoves().size();
        if (table.isRenju() && rs.phase(rn) == RenjuLiveState.Phase.SELECTION
                && table.isMyTurn(me) && !board.isRenjuArmed()) {
            board.beginRenjuSelection();
        }
        if (table.isGo() && table.getGameState().state == State.STARTED && table.isMyTurn(me)) {
            playButton.setVisibility(View.VISIBLE);
            playButton.setText(R.string.pass);
        } else {
            playButton.setVisibility(View.GONE);
        }
        updateRenjuActionButtons();
        if (table.isGo() && (table.getGameState().goState == GoState.MARKSTONES || table.getGameState().goState == GoState.EVALUATESTONES)) {
            board.setGoTerritoryByPlayer(table.getTerritories());
            board.setGoDeadStonesByPlayer(table.getGoDeadStonesByPlayer());
        } else {
            board.clearGoStructures();
        }
        board.invalidate();
        showGoDialog();
    }

    public void rejectGoState() {
        if (!isAdded()) return;
        table.rejectAndContinue();
        if (table.isGo() && table.getGameState().state == State.STARTED && table.isMyTurn(me)) {
            playButton.setVisibility(View.VISIBLE);
            playButton.setText(R.string.pass);
        } else {
            playButton.setVisibility(View.GONE);
        }
        updateRenjuActionButtons();
        board.clearGoStructures();
        board.invalidate();
    }

    private void showGoDialog() {
        if (table.isGo() && table.getGameState().state == State.STARTED) {
            if (table.getGameState().goState == GoState.EVALUATESTONES && table.showEvaluateDialog(me)) {
                final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
                builder.setTitle(table.getScoreMessage());
                String[] options = {getString(R.string.accept), getString(R.string.reject)};
                builder.setItems(options, (dialog, which) -> {
                    int passMove = table.getGridSize() * table.getGridSize();
                    switch (which) {
                        case 0:
                            mListener.sendEvent("{\"dsgMoveTableEvent\":{\"move\":" + passMove + ",\"moves\":[" + passMove + "],\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
                            break;
                        case 1:
                            mListener.sendEvent("{\"dsgRejectGoStateEvent\":{\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
                            break;
                    }
                    // the user clicked on colors[which]
                });
                AlertDialog dlg = builder.create();
                dlg.setCanceledOnTouchOutside(false);
                Window window = dlg.getWindow();
                WindowManager.LayoutParams wlp = window.getAttributes();
                wlp.gravity = Gravity.BOTTOM;
                dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                window.setAttributes(wlp);
                dlg.show();
            } else if (table.getGameState().goState == GoState.MARKSTONES && table.isMyTurn(me)
                    && table.startMarkStones()) {
                final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
                builder.setMessage(activity.getString(R.string.double_pass_live));
                AlertDialog dlg = builder.create();
                Window window = dlg.getWindow();
                WindowManager.LayoutParams wlp = window.getAttributes();
                wlp.gravity = Gravity.BOTTOM;
                dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                window.setAttributes(wlp);
                dlg.show();
            }
        }
    }

    public void updateGameState(int state) {
        if (!isAdded()) return;
        if (state == 2 && table.getGameState().state != State.PAUSED) {
            board.clearGoStructures();
        }
        table.updateGameState(state);
        gameStateChanged();
    }

    public void gameStateChanged() {
        if (!isAdded()) return;
        if (table.getGameState().state == State.STARTED) {
            // Renju move 1 is NOT auto-placed by the server; the client must send the centre.
            // Only black (seat 1) satisfies isMyTurn at n=0, so only black sends it, exactly once.
            if (!renjuFirstMoveSent && table.isRenju() && table.getMoves().isEmpty() && table.isMyTurn(me)) {
                sendRenjuFirstMove();
                renjuFirstMoveSent = true;
            }
            board.invalidate();
            if (table.isTimed()) {
                timerUpdater.run();
            }
            if (countDownTimer != null) {
                countDownTimer.cancel();
                countDownTimer = null;
            }
            if (waitForPlayerReturnDialog != null) {
                waitForPlayerReturnDialog.dismiss();
                waitForPlayerReturnDialog = null;
            }
        } else {
            // Not STARTED (NOTSTARTED / PAUSED / HALFSET): re-arm the renju auto-first-move guard
            // so a fresh game (or rematch) sends move 1 again when it next starts.
            renjuFirstMoveSent = false;
            timerHandler.removeCallbacks(timerUpdater);
            if (table.getGameState().state == State.PAUSED && table.isSeated(me)) {
                final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
                builder.setNegativeButton(getString(R.string.resign), (dialog, which) -> sendResign());
                waitForPlayerReturnDialog = builder.create();
                waitForPlayerReturnDialog.setTitle("1:00");
                waitForPlayerReturnDialog.setMessage(getString(R.string.player_disconnected));
                Window window = waitForPlayerReturnDialog.getWindow();
                WindowManager.LayoutParams wlp = window.getAttributes();
                wlp.gravity = Gravity.BOTTOM;
//                waitForPlayerReturnDialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                window.setAttributes(wlp);
                waitForPlayerReturnDialog.setOnDismissListener(dialogInterface -> {
                    if (countDownTimer != null) {
                        countDownTimer.cancel();
                        countDownTimer = null;
                        waitForPlayerReturnDialog = null;
                    }
                });
                waitForPlayerReturnDialog.show();
                countDownTimer = new CountDownTimer(60 * 1000, 1000) {
                    @Override
                    public void onTick(long l) {
                        long seconds = l / 1000;
                        waitForPlayerReturnDialog.setTitle((seconds / 60) + ":" + (seconds % 60));
                    }

                    @Override
                    public void onFinish() {
                        if (waitForPlayerReturnDialog != null) {
                            waitForPlayerReturnDialog.dismiss();
                            waitForPlayerReturnDialog = null;
                        }
                    }
                }.start();
            }
        }
        if (table.getSeats().size() == 2 && table.isSeated(me) && (table.getGameState().state == State.NOTSTARTED || table.getGameState().state == State.HALFSET)) {
            playButton.setText(getString(R.string.play));
            playButton.setVisibility(View.VISIBLE);
        } else if (table.isGo() && table.getGameState().state == State.STARTED && table.isMyTurn(me)) {
            playButton.setVisibility(View.VISIBLE);
            playButton.setText(R.string.pass);
        } else {
            playButton.setVisibility(View.GONE);
        }
        updateRenjuActionButtons();
    }

    public void updateTimer() {
        if (!isAdded()) return;
        synchronized (this) {
            int currentPlayer = table.currentPlayer();
            table.updateTimer(false, currentPlayer, -1);
            Map<String, Long> timer = table.getGameState().timers.get(currentPlayer);
            TextView screenTimer = p1Timer;
            if (currentPlayer == 2) {
                screenTimer = p2Timer;
            }

            long minutes = table.getTimer().get("initialMinutes");
            long seconds = table.getTimer().get("incrementalSeconds");
            long tenths = -1;
            if (timer.get("millis") != null) {
                long millisVal = Math.max(0, timer.get("millis"));
                minutes = millisVal / 1000 / 60;
                seconds = millisVal / 1000 % 60;
                if (minutes == 0 && seconds < 12) {
                    tenths = millisVal / 100 % 10;
                }
            }
            if (tenths > -1) {
                screenTimer.setText(String.format(java.util.Locale.US, "%d:%02d.%d", minutes, seconds, tenths));
            } else {
                screenTimer.setText(String.format(java.util.Locale.US, "%d:%02d", minutes, seconds));
            }
        }
    }

    // InflateParams: settingsView is AlertDialog content (setView), no parent at inflation time.
    // ClickableViewAccessibility: the gameSpinner OnTouchListener only hides the keyboard and returns false,
    // so the spinner's own click handling still runs; calling performClick() there would double-fire it.
    @SuppressLint({"InflateParams", "ClickableViewAccessibility"})
    private void initializeSettingsView() {
        if (settingsView == null) {
            settingsView = activity.getLayoutInflater().inflate(R.layout.live_table_settings, null);
            timedChoice = settingsView.findViewById(R.id.timedChoice);
            timedChoice.setOnClickListener(view -> {
                if (timedChoice.getText().toString().equals(getString(R.string.yes))) {
                    timedChoice.setText(getString(R.string.no));
                } else {
                    timedChoice.setText(getString(R.string.yes));
                }
                sendTableChange();
            });
            ratedChoice = settingsView.findViewById(R.id.ratedChoice);
            ratedChoice.setOnClickListener(view -> {
                if (ratedChoice.getText().toString().equals(getString(R.string.yes))) {
                    ratedChoice.setText(getString(R.string.no));
                } else {
                    ratedChoice.setText(getString(R.string.yes));
                }
                sendTableChange();
            });
            privateChoice = settingsView.findViewById(R.id.privateChoice);
            privateChoice.setOnClickListener(view -> {
                if (privateChoice.getText().toString().equals(getString(R.string.public_table))) {
                    privateChoice.setText(getString(R.string.private_table));
                } else {
                    privateChoice.setText(getString(R.string.public_table));
                }
                sendTableChange();
            });
            initialMinutesView = settingsView.findViewById(R.id.initialMinutesInput);
            incrementalSecondsView = settingsView.findViewById(R.id.incrementalSecondsInput);
            gameSpinner = settingsView.findViewById(R.id.gameSpinner);
            ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(activity,
                    R.array.game_types_array, android.R.layout.simple_spinner_item);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            gameSpinner.setAdapter(adapter);
            gameSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    sendTableChange();
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {

                }
            });
            gameSpinner.setOnTouchListener((view, motionEvent) -> {
                InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
                return false;
            });
            AlertDialog.Builder helpBuilder = new AlertDialog.Builder(activity);
            helpBuilder.setTitle(getString(R.string.table_settings));
            helpBuilder.setView(settingsView);
            tableSettingsWindow = helpBuilder.create();
            tableSettingsWindow.setCanceledOnTouchOutside(true);
            tableSettingsWindow.setOnDismissListener(dialogInterface -> sendTableChange());
        }
        int gameIndex = (table.getGame() - 1) / 2;
        if (gameIndex >= 0 && gameIndex < gameSpinner.getCount()) { // unknown game id: keep the default selection
            gameSpinner.setSelection(gameIndex);
        }
        if (table.isTimed()) {
            timedChoice.setText(getString(R.string.yes));
        } else {
            timedChoice.setText(getString(R.string.no));
        }
        if (table.isRated()) {
            ratedChoice.setText(getString(R.string.yes));
        } else {
            ratedChoice.setText(getString(R.string.no));
        }
        initialMinutesView.setText(String.valueOf(table.getTimer().get("initialMinutes")));
        incrementalSecondsView.setText(String.valueOf(table.getTimer().get("incrementalSeconds")));
        tableSettingsWindow.show();
    }

    public void showArenaJoinRequest() {
        if (!isArenaTable || arenaAdapter == null) return;
        if (arenaRequestDialog != null && arenaRequestDialog.isShowing()) return;

        arenaList = new RecyclerView(activity);
        arenaList.setLayoutManager(new LinearLayoutManager(activity));
        arenaList.setAdapter(arenaAdapter);
        arenaList.setItemAnimator(null);
        arenaFreezeSpinner = new ProgressBar(activity);
        arenaFreezeSpinner.setIndeterminate(true);
        FrameLayout container = new FrameLayout(activity);
        container.addView(arenaList, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        container.addView(arenaFreezeSpinner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // tap = accept (single tap only, so scroll/fling end does not accept)
        final android.view.GestureDetector tapDetector =
                new android.view.GestureDetector(activity, new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onSingleTapUp(MotionEvent e) {
                        return true;
                    }
                });
        arenaList.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override
            public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                if (!arenaModel.isInteractive()) {
                    // Frozen, or an accept/decline awaits the server: swallow the gesture.
                    return true;
                }
                View child = rv.findChildViewUnder(e.getX(), e.getY());
                if (child != null && tapDetector.onTouchEvent(e)) {
                    arenaAdapter.accept(rv.getChildAdapterPosition(child));
                    return true;
                }
                return false;
            }
        });

        // swipe = decline
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                                  @NonNull RecyclerView.ViewHolder t) {
                return false;
            }

            @Override
            public int getSwipeDirs(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                return arenaModel.isInteractive() ? super.getSwipeDirs(rv, vh) : 0;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                // No local removal. On success the model marks the row in flight and the adapter
                // rebinds it with a spinner, which brings the swiped view back. If nothing was sent
                // (stale position, or the list froze mid-swipe), put the view back here.
                int position = vh.getBindingAdapterPosition();
                if (!arenaAdapter.reject(position)) {
                    arenaAdapter.restoreSwipedRow(position);
                }
            }
        }).attachToRecyclerView(arenaList);

        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(getString(R.string.arena_tap_to_accept));
        builder.setView(container);
        builder.setNegativeButton(getString(R.string.arena_exit_table), (dialog, which) -> {
            activity.sendEvent("{\"dsgExitTableEvent\":{\"forced\":false,\"table\":" + table.getId() + ",\"booted\":false,\"time\":0}}");
            // Ruling C4: reset the model now, so a snapshot that lands before the exit echo
            // finds an empty, hidden list instead of re-popping the dialog with stale rows.
            dismissArenaJoinRequest();
        });
        arenaRequestDialog = builder.create();
        arenaRequestDialog.setCancelable(false);
        arenaRequestDialog.setCanceledOnTouchOutside(false);
        arenaRequestDialog.show();
        // From now on every snapshot freezes first, including the first row onto the empty list
        // (it grows the dialog and moves "Exit table"). dismissArenaJoinRequest's reset() undoes this.
        arenaModel.onShown();
        renderArenaFreeze();
    }

    public void dismissArenaJoinRequest() {
        if (arenaModel != null) arenaModel.reset();
        if (arenaRequestDialog != null) {
            arenaRequestDialog.dismiss();
            arenaRequestDialog = null;
        }
        arenaList = null;
        arenaFreezeSpinner = null;
    }

    /** dsgArenaJoinRequestsEvent for this table. Returns true when the snapshot holds a player who
     *  was not in the previous one, so the caller plays the new-request sound. */
    public boolean arenaJoinRequestsEvent(List<ArenaJoinRequest> requests) {
        if (arenaModel == null) return false;
        if (!requests.isEmpty() && arenaAdapter != null && table.getPlayers().size() <= 1) {
            // Ruling C1: a list that appears because of a snapshot opens frozen. Show the dialog
            // (which calls onShown()) before the snapshot applies, so its rows sit out the freeze
            // instead of landing tappable under the owner's finger. No-op while already showing.
            showArenaJoinRequest();
        }
        return arenaModel.onSnapshot(requests);
    }

    private void onArenaRequestsChanged() {
        if (arenaAdapter == null) return; // no view yet: onViewCreated renders the model
        arenaAdapter.render();
        if (!arenaModel.rows().isEmpty() && table.getPlayers().size() <= 1) {
            showArenaJoinRequest(); // no-op while it is already showing
        }
        renderArenaFreeze();
    }

    private void renderArenaFreeze() {
        if (arenaList == null || arenaFreezeSpinner == null) return;
        boolean frozen = arenaModel.isFrozen();
        // Empty snapshot: the list hides; the dialog stays as the owner's waiting screen with "Exit table".
        // While the first rows are held the list is still hidden and only the spinner shows.
        arenaList.setVisibility(arenaModel.rows().isEmpty() ? View.GONE : View.VISIBLE);
        arenaList.setAlpha(frozen ? 0.4f : 1f);
        arenaFreezeSpinner.setVisibility(frozen ? View.VISIBLE : View.GONE);
    }

    private void sendTableChange() {
        String timedStr = "false";
        if (timedChoice.getText().toString().equals(getString(R.string.yes))) {
            timedStr = "true";
        }
        String ratedStr = "false";
        if (ratedChoice.getText().toString().equals(getString(R.string.yes))) {
            ratedStr = "true";
        }
        String typeStr = "1";
        if (privateChoice.getText().toString().equals(getString(R.string.private_table))) {
            typeStr = "2";
        }
        if (mListener != null) {
            mListener.sendEvent("{\"dsgChangeStateTableEvent\":{\"timed\":" + timedStr +
                    ",\"initialMinutes\":" + initialMinutesView.getText() +
                    ",\"incrementalSeconds\":" + incrementalSecondsView.getText() +
                    ",\"rated\":" + ratedStr +
                    ",\"game\":" + (gameSpinner.getSelectedItemPosition() * 2 + 1) +
                    ",\"tableType\":" + typeStr + ",\"player\":\"" + me +
                    "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    private void showGameActions(boolean myTurn) {
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        if (table.isGo()) {
            if (table.getGameState().state == State.STARTED &&
                    ((table.getGameState().goState == GoState.PLAY && !myTurn) || (table.getGameState().goState == GoState.MARKSTONES && myTurn))) {
                String[] options = {getString(R.string.score), getString(R.string.request_undo), getString(R.string.resign), getString(R.string.request_cancel), getString(R.string.dismiss)};
                builder.setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            scoreGame();
                            break;
                        case 1:
                            sendUndoRequest();
                            break;
                        case 2:
                            sendResign();
                            break;
                        case 3:
                            sendCancelRequest();
                            break;
                    }
                });
            } else {
                String[] options = {getString(R.string.score), getString(R.string.resign), getString(R.string.request_cancel), getString(R.string.dismiss)};
                builder.setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            scoreGame();
                            break;
                        case 1:
                            sendResign();
                            break;
                        case 2:
                            sendCancelRequest();
                            break;
                    }
                });
            }

        } else if (!myTurn) {
            String[] options = {getString(R.string.request_undo), getString(R.string.resign), getString(R.string.request_cancel), getString(R.string.dismiss)};
            builder.setItems(options, (dialog, which) -> {
                switch (which) {
                    case 0:
                        sendUndoRequest();
                        break;
                    case 1:
                        sendResign();
                        break;
                    case 2:
                        sendCancelRequest();
                        break;
                }
                // the user clicked on colors[which]
            });
        } else {
            String[] options = {getString(R.string.resign), getString(R.string.request_cancel), getString(R.string.dismiss)};
            builder.setItems(options, (dialog, which) -> {
                switch (which) {
                    case 0:
                        sendResign();
                        break;
                    case 1:
                        sendCancelRequest();
                        break;
                }
                // the user clicked on colors[which]
            });
        }
        builder.show();
    }

    private void sendResign() {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgResignTableEvent\":{\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    private void sendCancelRequest() {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgCancelRequestTableEvent\":{\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    private void sendUndoRequest() {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgUndoRequestTableEvent\":{\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    private void scoreGame() {
        board.setGoTerritoryByPlayer(table.getTerritories());
        addText("* " + table.getScoreMessage());
        board.invalidate();
    }

    public void cancelRequest(String player) {
        if (!isAdded()) return;
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.requests_cancellation, player));
        String[] options = {getString(R.string.accept), getString(R.string.decline)};
        builder.setItems(options, (dialog, which) -> {
            switch (which) {
                case 0:
                    sendCancelReply(true);
                    break;
                case 1:
                    sendCancelReply(false);
                    break;
            }
            // the user clicked on colors[which]
        });
        AlertDialog dlg = builder.create();
        dlg.setCanceledOnTouchOutside(false);
        Window window = dlg.getWindow();
        WindowManager.LayoutParams wlp = window.getAttributes();
        wlp.gravity = Gravity.BOTTOM;
        dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setAttributes(wlp);
        dlg.show();
    }

    private void sendCancelReply(boolean accept) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgCancelReplyTableEvent\":{\"accepted\":" + (accept ? "true" : "false") + ",\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    public void undoRequested(String player) {
        if (!isAdded()) return;
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.requests_undo, player));
        String[] options = {getString(R.string.accept), getString(R.string.decline)};
        builder.setItems(options, (dialog, which) -> {
            switch (which) {
                case 0:
                    sendUndoReply(true);
                    break;
                case 1:
                    sendUndoReply(false);
                    break;
            }
            // the user clicked on colors[which]
        });
        AlertDialog dlg = builder.create();
        dlg.setCanceledOnTouchOutside(false);
        Window window = dlg.getWindow();
        WindowManager.LayoutParams wlp = window.getAttributes();
        wlp.gravity = Gravity.BOTTOM;
        dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setAttributes(wlp);
        dlg.show();
    }

    private void sendUndoReply(boolean accept) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgUndoReplyTableEvent\":{\"accepted\":" + (accept ? "true" : "false") + ",\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    /** Incoming draw offer from the opponent. Bottom dialog; back-dismiss leaves the offer
     * pending (the player's next move declines it server-side). */
    public void drawOffered(String player) {
        if (!isAdded()) return;
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.offers_draw, player));
        String[] options = {getString(R.string.accept), getString(R.string.decline)};
        builder.setItems(options, (dialog, which) -> {
            switch (which) {
                case 0:
                    sendDrawReply(true);
                    break;
                case 1:
                    sendDrawReply(false);
                    break;
            }
        });
        AlertDialog dlg = builder.create();
        dlg.setCanceledOnTouchOutside(false);
        Window window = dlg.getWindow();
        WindowManager.LayoutParams wlp = window.getAttributes();
        wlp.gravity = Gravity.BOTTOM;
        dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setAttributes(wlp);
        dlg.show();
    }

    private void sendDrawReply(boolean accept) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgRenju" + (accept ? "Accept" : "Reject")
                    + "DrawTableEvent\":{\"player\":\"" + me + "\",\"table\":"
                    + table.getId() + ",\"time\":0}}");
        }
    }

    /** The opponent rejected our draw offer: disarm and notify. */
    public void onDrawRejected(String player) {
        if (!isAdded()) return;
        setDrawArmed(false);
        Toast.makeText(activity, getString(R.string.draw_declined), Toast.LENGTH_SHORT).show();
    }

    public void showDPenteChoice() {
        if (!isAdded()) return;
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.continue_as));
        String[] options = {getString(R.string.p1white), getString(R.string.p2black)};
        builder.setItems(options, (dialog, which) -> {
            switch (which) {
                case 0:
                    sendDPenteChoice(true);
                    break;
                case 1:
                    sendDPenteChoice(false);
                    break;
            }
            // the user clicked on colors[which]
        });
        AlertDialog dlg = builder.create();
        dlg.setCanceledOnTouchOutside(false);
        Window window = dlg.getWindow();
        WindowManager.LayoutParams wlp = window.getAttributes();
        wlp.gravity = Gravity.BOTTOM;
//        wlp.flags &= ~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        window.setAttributes(wlp);
        dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        dlg.show();
    }

    private void sendDPenteChoice(boolean white) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgSwapSeatsTableEvent\":{\"swap\":" + (white ? "true" : "false") + ",\"silent\":false,\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }
    public void showSwap2Choice() {
        if (!isAdded()) return;
        System.out.println("swap2choice show");
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(activity.getString(R.string.continue_as));
        if (table.swap2ChoiceWithoutPass()) {
            String[] options = {getString(R.string.p1white), getString(R.string.p2black)};
            builder.setItems(options, (dialog, which) -> {
                switch (which) {
                    case 0:
                        sendSwap2Choice(false);
                        break;
                    case 1:
                        sendSwap2Choice(true);
                        break;
                }
            });
        } else {
            String[] options = {getString(R.string.p1white), getString(R.string.p2black), getString(R.string.swap2pass)};
            builder.setItems(options, (dialog, which) -> {
                switch (which) {
                    case 0:
                        sendSwap2Choice(true);
                        break;
                    case 1:
                        sendSwap2Choice(false);
                        break;
                    case 2:
                        sendSwap2Pass();
                        break;
                }
            });
        }
        AlertDialog dlg = builder.create();
        dlg.setCanceledOnTouchOutside(false);
        Window window = dlg.getWindow();
        WindowManager.LayoutParams wlp = window.getAttributes();
        wlp.gravity = Gravity.BOTTOM;
        window.setAttributes(wlp);
        dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        dlg.show();
    }

    private void sendSwap2Choice(boolean swap) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgSwapSeatsTableEvent\":{\"swap\":" + (swap ? "true" : "false") + ",\"silent\":false,\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }
    private void sendSwap2Pass() {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgSwap2PassTableEvent\":{\"silent\":false,\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    void sendRenjuSwap(boolean swap, int move) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgRenjuTaraguchiSwapTableEvent\":{\"swap\":" + (swap ? "true" : "false") + ",\"move\":" + move + ",\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    void sendRenjuOffer10(int[] moves) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgRenjuTaraguchiOffer10TableEvent\":{\"moves\":[" + csv(moves) + "],\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    void sendRenjuSelect1(int move) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgRenjuTaraguchi10Select1TableEvent\":{\"move\":" + move + ",\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    /**
     * Raise the renju swap/branch choice dialog when the decision now falls to me. The caller has
     * already run advanceRenjuAfterMove; the board's PLACE/OFFER/SELECTION/PENDING arming
     * (isRenjuArmed) suppresses a re-raise until the next server echo.
     */
    private void maybeRaiseRenjuChoice() {
        if (table.isRenju() && table.renjuChoiceNow() && table.isMyTurn(me) && !board.isRenjuArmed()) {
            showRenjuChoice();
        }
    }

    /** Renju move 1 is the centre (index 112 on a 15x15 board); sent as a normal move by black. */
    void sendRenjuFirstMove() {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgMoveTableEvent\":{\"move\":112,\"moves\":[112],\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    /**
     * Taraguchi opening-choice dialog (swap2 methodology): a bottom, non-cancelable AlertDialog
     * whose items are chosen dynamically from the renju state. Mirrors showSwap2Choice's window
     * configuration. SELECTION (white picking one of the ten) is handled on the board, not here.
     */
    public void showRenjuChoice() {
        if (!isAdded()) return;
        final RenjuLiveState rs = table.getGameState().renjuState;
        final int n = table.getMoves().size();
        final List<String> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        if (rs.showSwap(n)) {
            labels.add(getString(R.string.renju_swap_take_over));
            actions.add(() -> { board.markRenjuPending(); sendRenjuSwap(true, -1); });
        }
        if (rs.showDeclinePlace(n)) {
            final boolean bare = (n == 5); // window-5 bare decline: no stone is placed
            labels.add(getString(R.string.renju_dont_swap));
            actions.add(() -> {
                if (bare) {
                    board.markRenjuPending();
                    sendRenjuSwap(false, -1);
                } else {
                    board.beginRenjuPlace(); // arm board; the tapped stone sends sendRenjuSwap(false, m)
                }
            });
        }
        if (rs.showOffer10(n)) {
            labels.add(getString(R.string.renju_place_ten));
            actions.add(() -> {
                board.beginRenjuOffer(); // arm board 10-pick (the 10th tap auto-sends)
                Toast.makeText(activity, getString(R.string.renju_offer_progress, board.renjuPickCount()), Toast.LENGTH_SHORT).show();
            });
        }
        if (labels.isEmpty()) return;
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setItems(labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run());
        AlertDialog dlg = builder.create();
        dlg.setCanceledOnTouchOutside(false);
        Window window = dlg.getWindow();
        WindowManager.LayoutParams wlp = window.getAttributes();
        wlp.gravity = Gravity.BOTTOM;
        window.setAttributes(wlp);
        dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        renjuDialog = dlg;
        dlg.show();
    }

    /**
     * Called by the activity (Task D1) when a renju swap / offer10 / select1 echo — or a renju
     * swapSeats echo — arrives. On the UI thread: dismiss any open choice dialog, clear board
     * arming, then refresh — enter SELECTION on the board if the ten offers are now mine to pick
     * from, or re-raise the swap/branch dialog if a new decision has fallen to me (e.g. a take-over
     * handing the new black the branch choice).
     */
    public void onRenjuDecisionEcho(int tableId) {
        if (!isAdded() || table == null || tableId != table.getId()) return;
        activity.runOnUiThread(() -> {
            if (!isAdded()) return;
            if (renjuDialog != null) {
                if (renjuDialog.isShowing()) renjuDialog.dismiss();
                renjuDialog = null;
            }
            board.clearRenjuArming();
            board.invalidate();
            if (!table.isRenju()) return;
            final RenjuLiveState rs = table.getGameState().renjuState;
            final int n = table.getMoves().size();
            if (rs.phase(n) == RenjuLiveState.Phase.SELECTION && table.isMyTurn(me)) {
                board.beginRenjuSelection();
                Toast.makeText(activity, getString(R.string.renju_select_prompt), Toast.LENGTH_SHORT).show();
            } else if (table.renjuChoiceNow() && table.isMyTurn(me)) {
                showRenjuChoice();
            }
        });
    }

    /**
     * Called by the activity when the server rejects a renju decision/move (dsgMoveTableErrorEvent,
     * sent only to the sender). The local state is unchanged by a rejected send, so recovery is the
     * same clear-arming + re-raise that onRenjuDecisionEcho already performs: drop the board's
     * RENJU_PENDING arming, then restore the user's pending decision (SELECTION or the swap/branch
     * dialog) from the unchanged state.
     */
    public void onRenjuMoveError(int tableId) {
        onRenjuDecisionEcho(tableId);
    }

    private String csv(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(a[i]);
        }
        return sb.toString();
    }

    public void updateBoard() {
        board.invalidate();
    }

    public void undoMove() {
        if (!isAdded()) return;
        table.undoMove();
        if (table.isGo() && table.getGameState().state == State.STARTED && table.isMyTurn(me)) {
            playButton.setVisibility(View.VISIBLE);
            playButton.setText(R.string.pass);
        } else {
            playButton.setVisibility(View.GONE);
        }
        if (table.isGo() && (table.getGameState().goState == GoState.MARKSTONES || table.getGameState().goState == GoState.EVALUATESTONES)) {
            board.setGoTerritoryByPlayer(table.getTerritories());
            board.setGoDeadStonesByPlayer(table.getGoDeadStonesByPlayer());
        } else {
            board.clearGoStructures();
        }
        board.invalidate();
        showGoDialog();
    }

    private void showTablePlayers() {
        PlayersListAdapter listAdapter = new PlayersListAdapter(table.getPlayers(), getString(R.string.table_players), table.getGame());
        listAdapter.setInflater(activity.getLayoutInflater());
        View view = activity.getLayoutInflater().inflate(R.layout.onlineusers_listview, null);
        ExpandableListView listView = view.findViewById(R.id.onlineUsersListView);
        listView.setAdapter(listAdapter);

        AlertDialog.Builder helpBuilder = new AlertDialog.Builder(activity);
        helpBuilder.setView(view);
        AlertDialog tablePlayers = helpBuilder.create();
        tablePlayers.setCanceledOnTouchOutside(true);
        listView.expandGroup(0);
        listView.setOnGroupClickListener((parent, v, groupPosition, id) -> {
            return true; // This way the expander cannot be collapsed
        });

        tablePlayers.show();
    }

    private void showBootablePlayers() {
        final Map<String, LivePlayer> bootablePlayers = new HashMap<>(table.getPlayers());
        bootablePlayers.remove(me);
        final PlayersListAdapter listAdapter = new PlayersListAdapter(bootablePlayers, getString(R.string.boot_player), table.getGame());
        listAdapter.setInflater(activity.getLayoutInflater());
        View view = activity.getLayoutInflater().inflate(R.layout.onlineusers_listview, null);
        ExpandableListView listView = view.findViewById(R.id.onlineUsersListView);
        listView.setAdapter(listAdapter);

        AlertDialog.Builder helpBuilder = new AlertDialog.Builder(activity);
        helpBuilder.setView(view);
        final AlertDialog tablePlayers = helpBuilder.create();
        tablePlayers.setCanceledOnTouchOutside(true);
        listView.expandGroup(0);
        listView.setOnGroupClickListener((parent, v, groupPosition, id) -> {
            return true; // This way the expander cannot be collapsed
        });

        tablePlayers.show();

        listView.setOnChildClickListener((parent, v, groupPosition, childPosition, id) -> {
            LivePlayer player = listAdapter.playersArray.get(childPosition);
            bootPlayer(player.getName());
            tablePlayers.dismiss();
            return true;
        });

    }

    private void bootPlayer(String player) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgBootTableEvent\":{\"toBoot\":\"" + player + "\",\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    private void showInvitePlayers() {
        final Map<String, LivePlayer> invitePlayers = new HashMap<>(activity.tablesAndPlayers.players);
        for (String plr : table.getPlayers().keySet()) {
            invitePlayers.remove(plr);
        }
        for (Table tbl : activity.tablesAndPlayers.tables.values()) {
            if (tbl.getId() == this.table.getId()) {
                continue;
            }
            LivePlayer livePlayer = tbl.getSeats().get(1);
            if (livePlayer != null) {
                invitePlayers.remove(livePlayer.getName());
            }
            livePlayer = tbl.getSeats().get(2);
            if (livePlayer != null) {
                invitePlayers.remove(livePlayer.getName());
            }
        }

        final PlayersListAdapter listAdapter = new PlayersListAdapter(invitePlayers, getString(R.string.invite_player), table.getGame());
        listAdapter.setInflater(activity.getLayoutInflater());
        View view = activity.getLayoutInflater().inflate(R.layout.onlineusers_listview, null);
        ExpandableListView listView = view.findViewById(R.id.onlineUsersListView);
        listView.setAdapter(listAdapter);

        AlertDialog.Builder helpBuilder = new AlertDialog.Builder(activity);
        helpBuilder.setView(view);
        final AlertDialog tablePlayers = helpBuilder.create();
        tablePlayers.setCanceledOnTouchOutside(true);
        listView.expandGroup(0);
        listView.setOnGroupClickListener((parent, v, groupPosition, id) -> {
            return true; // This way the expander cannot be collapsed
        });

        tablePlayers.show();
        listView.setOnChildClickListener((parent, v, groupPosition, childPosition, id) -> {
            final LivePlayer player = listAdapter.playersArray.get(childPosition);

            AlertDialog.Builder builder = new AlertDialog.Builder(activity);
            final EditText invitationText = new EditText(activity);
            invitationText.setHint("(" + getString(R.string.optional_message) + ")");
            invitationText.setInputType(InputType.TYPE_CLASS_TEXT);
            final boolean kidMode = activity.tablesAndPlayers.isKid();
            if (!kidMode) {
                builder.setView(invitationText);
            }
            builder.setTitle(getString(R.string.invite_player_to_table, player.coloredNameString(invitationText.getLineHeight())));
            builder.setPositiveButton(activity.getString(R.string.send), (dialog, which) -> {
                String m_Text = kidMode ? "" : invitationText.getText().toString();
                String event = "{\"dsgInviteTableEvent\":{\"toInvite\":\"" + player.getName() + "\",\"inviteText\":\"" + m_Text + "\",\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}";
                if (mListener != null) {
                    mListener.sendEvent(event);
                }
            });
//                builder.setNegativeButton(activity.getString(R.string.cancel), new DialogInterface.OnClickListener() {
//                    @Override
//                    public void onClick(DialogInterface dialog, int which) {
//                        dialog.cancel();
//                    }
//                });
            builder.show();


            tablePlayers.dismiss();
            return true;
        });

    }

    public void waitingPlayerReturnTimeUp() {
        if (!isAdded()) return;
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
        if (waitForPlayerReturnDialog != null) {
            waitForPlayerReturnDialog.dismiss();
            waitForPlayerReturnDialog = null;
        }

        final AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle(getString(R.string.opponent_unavailable));
        builder.setMessage(getString(R.string.player_not_returned));
        builder.setPositiveButton(getString(R.string.cancel_set_game), (dialog, which) -> sendForceCancelResignTableEvent(true));
        builder.setNeutralButton(getString(R.string.resign), (dialog, which) -> sendResign());
        builder.setNegativeButton(getString(R.string.force_resign), (dialog, which) -> sendForceCancelResignTableEvent(false));
        opponentUnavailableDialog = builder.create();
        opponentUnavailableDialog.setCanceledOnTouchOutside(false);
        Window window = opponentUnavailableDialog.getWindow();
        WindowManager.LayoutParams wlp = window.getAttributes();
        wlp.gravity = Gravity.BOTTOM;
//        wlp.flags &= ~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        window.setAttributes(wlp);
        opponentUnavailableDialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        opponentUnavailableDialog.show();

    }

    private void sendForceCancelResignTableEvent(boolean cancel) {
        if (mListener != null) {
            mListener.sendEvent("{\"dsgForceCancelResignTableEvent\":{\"action\":" + (cancel ? 1 : 2) + ",\"player\":\"" + me + "\",\"table\":" + table.getId() + ",\"time\":0}}");
        }
    }

    @Override
    public void onDestroyView() {
        dismissArenaJoinRequest();
        arenaAdapter = null; // the model may still get snapshots; nothing renders without a view
        super.onDestroyView();
    }
}
