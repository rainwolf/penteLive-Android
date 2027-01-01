package be.submanifold.pentelive.liveGameRoom;

import be.submanifold.pentelive.*;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.google.android.material.tabs.TabLayout;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.appcompat.app.AlertDialog;

import android.text.InputType;
import android.text.method.LinkMovementMethod;
import android.text.method.ScrollingMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ExpandableListView;
import android.widget.TextView;


/**
 * A simple {@link Fragment} subclass.
 * Activities that contain this fragment must implement the
 * {@link LiveGameRoomFragment.OnFragmentInteractionListener} interface
 * to handle interaction events.
 * Use the {@link LiveGameRoomFragment#newInstance} factory method to
 * create an instance of this fragment.
 */
public class LiveGameRoomFragment extends Fragment {

    private LiveGameRoomActivity activity;
    private PlayersListAdapter playersListAdapter;
    private TableListAdapter tableListAdapter;
    private TextView mainRoomTextView;

    private String roomName;

    private OnFragmentInteractionListener mListener;

    public LiveGameRoomFragment() {
        // Required empty public constructor
    }

    public static LiveGameRoomFragment newInstance(String roomName) {
        LiveGameRoomFragment fragment = new LiveGameRoomFragment();
        Bundle args = new Bundle();
        args.putString("roomName", roomName);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            roomName = getArguments().getString("roomName");
        }

    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_live_game_room, container, false);
    }

    @Override
    public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
        ((TabLayout) getView().findViewById(R.id.segments)).addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getText() == getString(R.string.players)) {
                    getView().findViewById(R.id.playersList).setVisibility(View.VISIBLE);
                    getView().findViewById(R.id.tablesList).setVisibility(View.GONE);
                } else {
                    getView().findViewById(R.id.playersList).setVisibility(View.GONE);
                    getView().findViewById(R.id.tablesList).setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        activity = (LiveGameRoomActivity) getActivity();
        boolean isArena = roomName != null && roomName.toLowerCase(java.util.Locale.ROOT).contains("arena");
        if (isArena) {
            getView().findViewById(R.id.segments).setVisibility(View.GONE);
            getView().findViewById(R.id.playersList).setVisibility(View.GONE);
            getView().findViewById(R.id.tablesList).setVisibility(View.VISIBLE);
        }
        ExpandableListView expandableList = getView().findViewById(R.id.playersList);
        playersListAdapter = new PlayersListAdapter(activity.tablesAndPlayers.players, roomName, 1);
        expandableList.setAdapter(playersListAdapter);
        playersListAdapter.setInflater(activity.getLayoutInflater());
        playersListAdapter.setNameEffects(true);
        // A table opens on top of this fragment, which itself stays shown.
        final View playersList = expandableList;
        final FragmentManager fragments = getParentFragmentManager();
        fragments.addOnBackStackChangedListener(() ->
                NameEffects.setCovered(playersList, fragments.getBackStackEntryCount() > 0));
        expandableList.setOnGroupClickListener((expandableListView, view14, i, l) -> true);
        expandableList.expandGroup(0);

        expandableList = getView().findViewById(R.id.tablesList);
        tableListAdapter = new TableListAdapter(activity.tablesAndPlayers.tables, roomName, activity);
        expandableList.setAdapter(tableListAdapter);
        tableListAdapter.setInflater(activity.getLayoutInflater());
        expandableList.setOnGroupClickListener((expandableListView, view13, i, l) -> true);
        expandableList.expandGroup(0);
        expandableList.setOnChildClickListener((expandableListView, view12, i, i1, l) -> {
            int tableId = tableListAdapter.getTablesArray().get(i1).getId();
            if (isArena) {
                onArenaTableTapped(tableId);
            } else {
                activity.sendEvent("{\"dsgJoinTableEvent\":{\"table\":" + tableId + ",\"time\":0}}");
            }
            return true;
        });

        mainRoomTextView = getView().findViewById(R.id.mainRoomTextView);
        mainRoomTextView.setMovementMethod(new ScrollingMovementMethod());
        mainRoomTextView.setMovementMethod(LinkMovementMethod.getInstance());
        super.onViewCreated(view, savedInstanceState);

        activity.connectSocket();

        mainRoomTextView.setOnClickListener(view1 -> {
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
                    String event = "{\"dsgTextMainRoomEvent\":{\"text\":\"" + m_Text + "\", \"time\":0}}";
                    if (mListener != null) {
                        mListener.sendEvent(event);
                    }
                }
            });
//                builder.setNegativeButton(activity.getString(R.string.cancel), new DialogInterface.OnClickListener() {
//                    @Override
//                    public void onClick(DialogInterface dialog, int which) {
//                        dialog.cancel();
//                    }
//                });
            AlertDialog dlg = builder.create();
            dlg.show();
            dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        });
    }

    public void updateMainRoom() {
        playersListAdapter.updateList();
        tableListAdapter.updateList();
        mainRoomTextView.setText(activity.tablesAndPlayers.mainRoomText);
    }

    /** Spec C3: an unmarked table sends one request; a marked table asks before withdrawing; a
     *  table whose action still awaits dsgArenaMyRequestsEvent ignores the tap. */
    private void onArenaTableTapped(final int tableId) {
        switch (activity.arenaMyRequests.onTap(tableId)) {
            case REQUEST:
                activity.sendEvent(ArenaEvents.requestJoin(activity.getMe(), tableId));
                break;
            case CONFIRM_WITHDRAW:
                new AlertDialog.Builder(activity)
                        .setMessage(getString(R.string.arena_withdraw_confirm, tableId))
                        .setPositiveButton(getString(R.string.arena_withdraw), (dialog, which) -> {
                            if (activity.arenaMyRequests.confirmWithdraw(tableId)) {
                                activity.sendEvent(ArenaEvents.withdraw(activity.getMe(), tableId));
                            }
                        })
                        // android.R.string.cancel, as ArenaTableSetupDialog.java:71 does: the app's
                        // R.string.cancel is "Löschen" (Delete) in values-de/strings.xml:107.
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
                break;
            case IGNORE:
            default:
                break;
        }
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
}
