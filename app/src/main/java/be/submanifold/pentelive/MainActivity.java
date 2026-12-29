package be.submanifold.pentelive;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Point;
import android.util.DisplayMetrics;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ExpandableListView;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.PopupMenu;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.IntentCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.snackbar.Snackbar;
import com.kobakei.ratethisapp.RateThisApp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import be.submanifold.pentelive.net.NetErrors;
import be.submanifold.pentelive.net.ServerReply;

import be.submanifold.pentelive.blocked.BlockFlow;
import be.submanifold.pentelive.liveGameRoom.LobbyActivity;
import be.submanifold.pentelive.net.BaseUrlProvider;
import be.submanifold.pentelive.net.OkHttpPenteApi;
import be.submanifold.pentelive.net.PenteApi;
import be.submanifold.pentelive.net.PenteApiClient;
import be.submanifold.pentelive.net.PenteUrls;
import be.submanifold.pentelive.net.Result;
import be.submanifold.pentelive.net.Session;
import be.submanifold.pentelive.net.SharedPrefsSession;
import be.submanifold.pentelive.net.StaticBaseUrlProvider;
import be.submanifold.pentelive.net.WhosOnline;
import be.submanifold.pentelive.net.WhosOnlinePresenter;
import be.submanifold.pentelive.net.WhosOnlineView;


public class MainActivity extends AppCompatActivity {

    private PentePlayer player;
    private SwipeRefreshLayout swipeRefreshLayout;
    private DashboardListAdapter listAdapter;
    private View viewWithOpenButtons = null;
    private PopupWindow popupWindow;
    private PenteApi api;
    private PenteApiClient client;
    private PenteApiClient.Cancelable whosOnlineCancelable;
    private String pendingDeclineSetId;
    private Snackbar declineSnackbar;
    /** Set by InvitationActivity after a sent invitation to a named player; the next load highlights that row. */
    static String sentInvitationToHighlight;
    private Set<String> sentIdsBeforeSend = new java.util.HashSet<>();
    /** Notification-tap route (NotificationRouting.Type name + item ID), taken by the next load. */
    private String pendingRouteType;
    private String pendingRouteId;
    private View notifBanner;
    private final ActivityResultLauncher<String> notifPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> updateNotificationUi());


    @Override
    protected void onCreate(Bundle savedInstanceState) {

        PrefUtils.saveBooleanToPrefs(MainActivity.this, PrefUtils.PREFS_REGISTRATIONSUCCESSFUL_KEY, true);

        super.onCreate(savedInstanceState);
        MyApplication.setMainAlive(true);
        setContentView(R.layout.activity_main);
        Toolbar myToolbar = findViewById(R.id.my_toolbar);
        myToolbar.setTitle(getString(R.string.home));
        setSupportActionBar(myToolbar);
        this.player = IntentCompat.getParcelableExtra(getIntent(), "pentePlayer", PentePlayer.class);
        // A recreated activity (process death restore) gets its original intent back; its route
        // was already taken, so only a fresh start reads it.
        if (savedInstanceState == null) readRoute(getIntent());

        notifBanner = findViewById(R.id.notifBanner);
        findViewById(R.id.notifBannerSettings).setOnClickListener(v -> startActivity(
                new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        findViewById(R.id.notifBannerClose).setOnClickListener(v -> {
            NotificationAsk.markBannerDismissed(this);
            notifBanner.setVisibility(View.GONE);
        });

        Session session = new SharedPrefsSession(getApplicationContext());
        BaseUrlProvider baseUrl = new StaticBaseUrlProvider(PentePlayer.development);
        this.api = new OkHttpPenteApi(session, baseUrl);
        this.client = new PenteApiClient();

        ExpandableListView expandableList = findViewById(R.id.list);
        listAdapter = new DashboardListAdapter(this.player);
        expandableList.setAdapter(listAdapter);
        listAdapter.setInflater((LayoutInflater) getSystemService(Context.LAYOUT_INFLATER_SERVICE), this);


        swipeRefreshLayout = findViewById(R.id.swipeRefresh);
        swipeRefreshLayout.setOnRefreshListener(
                () -> refreshPlayer()
        );
        expandableList.setOnChildClickListener((parent, v, groupPosition, childPosition, id) -> {
//                System.out.println("kittycat " + childPosition + " of " + groupPosition );
            if (groupPosition == DashboardListAdapter.KOTHGROUP) {
                Intent intent = new Intent(getApplicationContext(), KingOfTheHillActivity.class);
                intent.putExtra("pentePlayer", player);
                intent.putExtra("kothSummary", player.getHills().get(childPosition));
                startActivity(intent);
                return true;
            }
            if (groupPosition == DashboardListAdapter.MESSAGESGROUP) {
                Intent intent = new Intent(getApplicationContext(), ReplyMessageActivity.class);
                intent.putExtra("message", player.getMessages().get(childPosition));
                startActivity(intent);
                return true;
            }
            if (groupPosition == DashboardListAdapter.TOURNAMENTGROUP) {
                Intent intent = new Intent(getApplicationContext(), WebViewActivity.class);
                String url = "google.com";
                if (player.getTournaments().get(childPosition).getTournamentState().equals("2")) {
                    url = PenteUrls.web("/gameServer/tournaments/status.jsp?eid=" + player.getTournaments().get(childPosition).getTournamentID());
                    //                        url = "https://10.0.2.2/gameServer/tournaments/status.jsp?eid=" + player.getTournaments().get(childPosition).getTournamentID();

                } else if (player.getTournaments().get(childPosition).getTournamentState().equals("1")) {
                    url = PenteUrls.web("/gameServer/tournaments/tournamentConfirm.jsp?eid=" + player.getTournaments().get(childPosition).getTournamentID());
                    //                        url = "https://10.0.2.2/gameServer/tournaments/tournamentConfirm.jsp?eid=" + player.getTournaments().get(childPosition).getTournamentID();

                } else {
                    url = PenteUrls.web("/gameServer/tournaments/statusRound.jsp?eid=" + player.getTournaments().get(childPosition).getTournamentID()
                            + "&round=" + player.getTournaments().get(childPosition).getRound());
                    //                        url = "https://10.0.2.2/gameServer/tournaments/statusRound.jsp?eid=" + player.getTournaments().get(childPosition).getTournamentID()
//                        + "&round=" + player.getTournaments().get(childPosition).getRound();

                }
                intent.putExtra("url", url);
                startActivity(intent);
            }
            if (viewWithOpenButtons != null && !viewWithOpenButtons.equals(v)) {
//                    Button button = (Button) findViewById(R.id.acceptButton);

                viewWithOpenButtons.findViewById(R.id.acceptButton).setVisibility(View.GONE);
                viewWithOpenButtons.findViewById(R.id.cancelButton).setVisibility(View.GONE);
                viewWithOpenButtons.findViewById(R.id.declineButton).setVisibility(View.GONE);
                viewWithOpenButtons.findViewById(R.id.blockButton).setVisibility(View.GONE);
                viewWithOpenButtons = null;
            }
            if (groupPosition == DashboardListAdapter.INVITATIONSGROUP ||
                    groupPosition == DashboardListAdapter.PUBLICINVITATIONSGROUP ||
                    groupPosition == DashboardListAdapter.SENTINVITATIONSGROUP) {
                if (groupPosition != DashboardListAdapter.SENTINVITATIONSGROUP) {
                    if (v.findViewById(R.id.acceptButton).getVisibility() == View.VISIBLE) {
                        v.findViewById(R.id.acceptButton).setVisibility(View.GONE);
                    } else {
                        v.findViewById(R.id.acceptButton).setVisibility(View.VISIBLE);
                        Button button = v.findViewById(R.id.acceptButton);
                        button.setOnClickListener(v13 -> {
                            String setID;
                            String opponentName = "";
                            if (groupPosition == DashboardListAdapter.INVITATIONSGROUP) {
                                setID = player.getInvitations().get(childPosition).getGameID();
                                opponentName = player.getInvitations().get(childPosition).getOpponentName();
                            } else {
                                setID = player.getPublicInvitations().get(childPosition).getGameID();
                                opponentName = player.getPublicInvitations().get(childPosition).getOpponentName();
                                if (player.getPublicInvitations().get(childPosition).getRatedNot().contains(", beginner")) {
                                    boolean noRemind = PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_NOBEGINNERACCEPTREMIND_KEY, false);
                                    if (!noRemind) {
                                        final AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                                        builder.setTitle(getString(R.string.warning));
                                        builder.setMessage(getString(R.string.beginner_invitation_accept));
                                        final String finalsetID = setID;
                                        final String finalOpponentName = opponentName;
                                        builder.setPositiveButton(getString(R.string.yes_accept), (dialog, which) -> {
                                            acceptInvitation(finalsetID, finalOpponentName);
                                            PrefUtils.savePlayerToPrefs(MainActivity.this, finalOpponentName);

                                            viewWithOpenButtons.findViewById(R.id.acceptButton).setVisibility(View.GONE);
                                            viewWithOpenButtons.findViewById(R.id.cancelButton).setVisibility(View.GONE);
                                            viewWithOpenButtons.findViewById(R.id.declineButton).setVisibility(View.GONE);
                                            viewWithOpenButtons.findViewById(R.id.blockButton).setVisibility(View.GONE);
                                        });
                                        builder.setNeutralButton(getString(R.string.dismiss), (dialog, which) -> {
                                            viewWithOpenButtons.findViewById(R.id.acceptButton).setVisibility(View.GONE);
                                            viewWithOpenButtons.findViewById(R.id.cancelButton).setVisibility(View.GONE);
                                            viewWithOpenButtons.findViewById(R.id.declineButton).setVisibility(View.GONE);
                                            viewWithOpenButtons.findViewById(R.id.blockButton).setVisibility(View.GONE);
                                        });
                                        AlertDialog dlg = builder.create();
                                        dlg.show();
                                        return;
                                    }

                                } else if (!player.isSubscriber()) { // check if enough credit.
                                    int remainingCredit = PrefUtils.getIntFromPrefs(MainActivity.this, PrefUtils.PREFS_OPENINVITATIONCREDIT_KEY, 2);
                                    if (remainingCredit < 1) {
                                        final AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
                                        builder.setTitle(getString(R.string.public_invitations_limit_reached));
                                        builder.setMessage(getString(R.string.public_invitations_limit_message));
                                        builder.setPositiveButton(getString(R.string.post_now), (dialog, which) -> {
                                            Intent intent = new Intent(getApplicationContext(), InvitationActivity.class);
                                            startActivity(intent);
                                        });
                                        builder.setNeutralButton(getString(R.string.subscribe_now), (dialog, which) ->
                                                startActivity(new Intent(MainActivity.this, StoreActivity.class)));
                                        AlertDialog dlg = builder.create();
                                        dlg.show();
                                        return;
                                    } else {
                                        remainingCredit -= 1;
                                        PrefUtils.saveIntToPrefs(MainActivity.this, PrefUtils.PREFS_OPENINVITATIONCREDIT_KEY, remainingCredit);
                                    }
                                }
                            }
                            acceptInvitation(setID, opponentName);
                            PrefUtils.savePlayerToPrefs(MainActivity.this, opponentName);

                            viewWithOpenButtons.findViewById(R.id.acceptButton).setVisibility(View.GONE);
                            viewWithOpenButtons.findViewById(R.id.cancelButton).setVisibility(View.GONE);
                            viewWithOpenButtons.findViewById(R.id.declineButton).setVisibility(View.GONE);
                            viewWithOpenButtons.findViewById(R.id.blockButton).setVisibility(View.GONE);
                        });
                        viewWithOpenButtons = v;
                    }
                }
                if (groupPosition == DashboardListAdapter.INVITATIONSGROUP) {
                    if (v.findViewById(R.id.declineButton).getVisibility() == View.VISIBLE) {
                        v.findViewById(R.id.declineButton).setVisibility(View.GONE);
                    } else {
                        v.findViewById(R.id.declineButton).setVisibility(View.VISIBLE);
                        Button button = v.findViewById(R.id.declineButton);
                        button.setOnClickListener(v12 -> scheduleDecline(player.getInvitations().get(childPosition)));
                    }
                    if (v.findViewById(R.id.blockButton).getVisibility() == View.VISIBLE) {
                        v.findViewById(R.id.blockButton).setVisibility(View.GONE);
                    } else {
                        v.findViewById(R.id.blockButton).setVisibility(View.VISIBLE);
                        // The block button is the row's overflow: it offers "Block player", which keeps its own confirmation.
                        v.findViewById(R.id.blockButton).setOnClickListener(v14 -> {
                            PopupMenu menu = new PopupMenu(MainActivity.this, v14);
                            menu.getMenu().add(R.string.block_dialog_title_generic).setOnMenuItemClickListener(item -> {
                                Game invitation = player.getInvitations().get(childPosition);
                                final String gameID = invitation.getGameID();
                                BlockFlow.confirmAndBlock(MainActivity.this, invitation.getOpponentName(),
                                        true,
                                        () -> player.respondInvitation(gameID, false, listAdapter));
                                return true;
                            });
                            menu.show();
                        });
                    }
                }
                if (groupPosition == DashboardListAdapter.SENTINVITATIONSGROUP) {
                    if (v.findViewById(R.id.cancelButton).getVisibility() == View.VISIBLE) {
                        v.findViewById(R.id.cancelButton).setVisibility(View.GONE);
                    } else {
                        v.findViewById(R.id.cancelButton).setVisibility(View.VISIBLE);
                        Button button = v.findViewById(R.id.cancelButton);
                        button.setOnClickListener(v1 -> player.cancelInvitation(player.getSentInvitations().get(childPosition).getGameID(), listAdapter));
                    }
                }
                // A second tap on the row collapses its buttons (the accept/decline/cancel toggles above).
                viewWithOpenButtons = v;
            }
            if (groupPosition == DashboardListAdapter.ACTIVEGAMESGROUP || groupPosition == DashboardListAdapter.NONACTIVEGAMESGROUP) {
                Game game;
                if (groupPosition == DashboardListAdapter.ACTIVEGAMESGROUP) {
                    game = player.getActiveGames().get(childPosition);
                } else {
                    game = player.getNonActiveGames().get(childPosition);
                }
                Intent intent = new Intent(getApplicationContext(), BoardActivity.class);
                intent.putExtra("game", game);
                startActivity(intent);
            }
            return false;
        });
        if (!PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_MESSAGES_COLLAPSED_KEY, false)) {
            expandableList.expandGroup(DashboardListAdapter.MESSAGESGROUP);
        }
        if (!PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_INVITATIONS_COLLAPSED_KEY, false)) {
            expandableList.expandGroup(DashboardListAdapter.INVITATIONSGROUP);
        }
        if (!PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_ACTIVEGAMES_COLLAPSED_KEY, false)) {
            expandableList.expandGroup(DashboardListAdapter.ACTIVEGAMESGROUP);
        }
        if (!PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_PUBLICINVITATIONS_COLLAPSED_KEY, false)) {
            expandableList.expandGroup(DashboardListAdapter.PUBLICINVITATIONSGROUP);
        }
        if (!PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_SENTINVITATIONS_COLLAPSED_KEY, false)) {
            expandableList.expandGroup(DashboardListAdapter.SENTINVITATIONSGROUP);
        }
        if (!PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_NONACTIVEGAMES_COLLAPSED_KEY, false)) {
            expandableList.expandGroup(DashboardListAdapter.NONACTIVEGAMESGROUP);
        }
        if (!PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_TOURNAMENTS_COLLAPSED_KEY, false)) {
            expandableList.expandGroup(DashboardListAdapter.TOURNAMENTGROUP);
        }
        if (!PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_KOTH_COLLAPSED_KEY, false)) {
            expandableList.expandGroup(DashboardListAdapter.KOTHGROUP);
        }
        boolean loadAvatars = PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_LOADAVATARS_KEY, false),
                showOnlyTB = PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_TBONLY_KEY, false);
        this.player.loadPlayer(this.listAdapter, loadAvatars, showOnlyTB);
//        System.out.println("messages " + player.getMessages().size());
        myToolbar.setOnMenuItemClickListener(menuItem -> {
            Intent intent;
            int itemId = menuItem.getItemId();
            if (itemId == R.id.play_human) {
                intent = new Intent(getApplicationContext(), InvitationActivity.class);
                startActivity(intent);
                return true;
            } else if (itemId == R.id.play_computer) {
                intent = new Intent(getApplicationContext(), InviteAIActivity.class);
                startActivity(intent);
                return true;
            } else if (itemId == R.id.social) {
                intent = new Intent(getApplicationContext(), SocialActivity.class);
                startActivity(intent);
                return true;
            } else if (itemId == R.id.play_mmai) {
                intent = new Intent(getApplicationContext(), MMAIActivity.class);
                startActivity(intent);
                return true;
            } else if (itemId == R.id.database) {
                if (player != null && PentePlayer.hasDBAccess()) {
                    intent = new Intent(getApplicationContext(), DatabaseActivity.class);
                    startActivity(intent);
                } else {
                    DisplayMetrics metrics = getResources().getDisplayMetrics();
                    Point size = new Point(metrics.widthPixels, metrics.heightPixels);

                    // PopupWindow content: no parent at inflation time.
                    @SuppressLint("InflateParams")
                    View policyView = ((LayoutInflater) getSystemService(Context.LAYOUT_INFLATER_SERVICE)).inflate(R.layout.db_subscribers_only, null, false);
//                        policyView.setBackgroundColor(Color.WHITE);
                    policyView.findViewById(R.id.subscribeButton).setOnClickListener(view -> {
                        popupWindow.dismiss();
                        startActivity(new Intent(MainActivity.this, StoreActivity.class));
                    });
                    popupWindow = new PopupWindow(policyView, size.x * 9 / 10, ViewGroup.LayoutParams.WRAP_CONTENT, true);
                    popupWindow.setFocusable(true);
                    popupWindow.setOutsideTouchable(true);
//                        popupWindow.setBackgroundDrawable(ContextCompat.getDrawable(MainActivity.this, R.drawable.border));
                    popupWindow.showAtLocation(findViewById(R.id.list), Gravity.TOP, 0, 260);
                    ((TextView) policyView.findViewById(R.id.informationView)).setText(getString(R.string.level_up_your_game));
//                            ((TextView) policyView.findViewById(R.id.informationView)).setMovementMethod(new ScrollingMovementMethod());
                    popupWindow.setOnDismissListener(() -> findViewById(R.id.list).setAlpha(1.0f));
                    findViewById(R.id.list).setAlpha(0.05f);
                }
                return true;
            } else if (itemId == R.id.action_new_message) {
                intent = new Intent(getApplicationContext(), SendMessageActivity.class);
                startActivity(intent);
                return true;
            } else if (itemId == R.id.moreSettings) {
                intent = new Intent(getApplicationContext(), SettingsActivity.class);
                startActivity(intent);
                return true;
            } else if (itemId == R.id.action_show_stats) {
                DisplayMetrics metrics = getResources().getDisplayMetrics();
                Point size = new Point(metrics.widthPixels, metrics.heightPixels);

                LayoutInflater inflater = (LayoutInflater) getSystemService(Context.LAYOUT_INFLATER_SERVICE);
                // PopupWindow content: no parent at inflation time.
                @SuppressLint("InflateParams")
                View popUpView = inflater.inflate(R.layout.ratingstats_listview, null);
//                    popUpView.setBackgroundColor(Color.BLUE);
                popupWindow = new PopupWindow(popUpView, size.x * 4 / 5, ViewGroup.LayoutParams.WRAP_CONTENT, true);
                ExpandableListView ratingListView;
                ratingListView = popupWindow.getContentView().findViewById(R.id.ratingStatsListView);
                RatingStatsListAdapter adapter = new RatingStatsListAdapter(player.getRatingStats());
                adapter.setInflater(inflater, MainActivity.this);
                adapter.setTbRatings(player.getTbRatings());
                ratingListView.setAdapter(adapter);
                ratingListView.expandGroup(0);
                ratingListView.setOnGroupClickListener((parent, v, groupPosition, id) -> {
                    return true; // This way the expander cannot be collapsed
                });
                ratingListView.setOnChildClickListener((parent, v, groupPosition, childPosition, id) -> {
                    String username = PentePlayer.mPlayerName;
                    int gameInt = player.getRatingStats().get(childPosition).getGameId();
                    String url = "https://www.pente.org/gameServer/viewLiveGames?p=" + username + "&g=" + gameInt;
                    Intent intent1 = new Intent(MainActivity.this, WebViewActivity.class);
                    intent1.putExtra("url", url);
                    startActivity(intent1);

                    return true;
                });

                popupWindow.setFocusable(true);
                popupWindow.setBackgroundDrawable(AppCompatResources.getDrawable(MainActivity.this, R.drawable.border));
                popupWindow.setOutsideTouchable(true);
                popupWindow.showAtLocation(findViewById(R.id.list), Gravity.TOP, 0, 260);
                popupWindow.setOnDismissListener(() -> findViewById(R.id.list).setAlpha(1.0f));
                findViewById(R.id.list).setAlpha(0.05f);

                return true;
            } else if (itemId == R.id.onlineUsers) {
                WhosOnlineListAdapter onlineListAdapter = new WhosOnlineListAdapter(player);
                onlineListAdapter.setInflater((LayoutInflater) getSystemService(Context.LAYOUT_INFLATER_SERVICE), MainActivity.this);

                WhosOnlinePresenter whosOnlinePresenter = new WhosOnlinePresenter(new WhosOnlineView() {
                    @Override
                    public void renderWhosOnline(WhosOnline data) {
                        showWhosOnlinePopup(onlineListAdapter, data.rooms);
                    }

                    @Override
                    public void showError(Result.Reason reason) {
                        Toast.makeText(MainActivity.this, getString(R.string.error_connecting), Toast.LENGTH_SHORT).show();
                    }
                });
                if (whosOnlineCancelable != null) { whosOnlineCancelable.cancel(); }
                whosOnlineCancelable = client.enqueue(() -> api.whosOnline(), whosOnlinePresenter::onResult);

                return true;
            } else if (itemId == R.id.live_games) {
                intent = new Intent(getApplicationContext(), LobbyActivity.class);
                startActivity(intent);
                return true;
            }

            return false;
        });
//        Intent intent = new Intent(getApplicationContext(), LobbyActivity.class);
//        startActivity(intent);


        askForRating();

//        Intent intent = new Intent(getApplicationContext(), LobbyActivity.class);
//        startActivity(intent);
    }


    //This is the handler that will manager to process the broadcast intent
    private final BroadcastReceiver mMessageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {

            // Extract data included in the Intent
            String message = intent.getStringExtra("message");
            boolean loadAvatars = PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_LOADAVATARS_KEY, false),
                    showOnlyTB = PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_TBONLY_KEY, false);
            player.loadPlayer(listAdapter, loadAvatars, showOnlyTB);

            if (message != null && !message.isEmpty()) {
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        }
    };

    @Override
    public void onResume() {
        super.onResume();
        MyApplication.activityResumed(this);
        boolean loadAvatars = PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_LOADAVATARS_KEY, false),
                showOnlyTB = PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_TBONLY_KEY, false);
        // Home shows everything, so its notifications are read.
        NotificationManagerCompat.from(this).cancelAll();
        this.player.loadPlayer(this.listAdapter, loadAvatars, showOnlyTB, result -> {
            if (isFinishing() || isDestroyed()) return;
            // Take the tap route on the first completed load whatever the result, so a stale
            // route never fires later; only an OK load routes (a failed one shows the error).
            String routeType = pendingRouteType;
            String routeId = pendingRouteId;
            pendingRouteType = null;
            pendingRouteId = null;
            if (result == PentePlayer.LoadResult.FAILED) showLoadError();
            if (result == PentePlayer.LoadResult.OK) {
                highlightSentInvitation();
                if (routeType != null) performRoute(routeType, routeId);
            }
        });
        ContextCompat.registerReceiver((MainActivity.this), mMessageReceiver, new IntentFilter("unique_name"), ContextCompat.RECEIVER_NOT_EXPORTED);
        MyApplication.billing().attach(this);
        MyApplication.billing().resync(false);
        updateNotificationUi();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readRoute(intent);
    }

    private void readRoute(Intent intent) {
        if (intent == null || !intent.hasExtra(NotificationRouting.EXTRA_TYPE)) return;
        pendingRouteType = intent.getStringExtra(NotificationRouting.EXTRA_TYPE);
        pendingRouteId = intent.getStringExtra(NotificationRouting.EXTRA_ID);
        intent.removeExtra(NotificationRouting.EXTRA_TYPE);
        intent.removeExtra(NotificationRouting.EXTRA_ID);
    }

    /** Opens what a tapped notification was about, against the freshly loaded dashboard. */
    private void performRoute(String typeName, String id) {
        NotificationRouting.Type t;
        try {
            t = NotificationRouting.Type.valueOf(typeName);
        } catch (IllegalArgumentException e) {
            return;
        }
        Game game = null;
        Message message = null;
        if (t == NotificationRouting.Type.MOVE && id != null) {
            game = findGame(player.getActiveGames(), id);
            if (game == null) game = findGame(player.getNonActiveGames(), id);
        } else if (t == NotificationRouting.Type.MESSAGE && id != null && player.getMessages() != null) {
            for (Message m : player.getMessages()) {
                if (id.equals(m.getMessageID())) {
                    message = m;
                    break;
                }
            }
        }
        boolean found = game != null || message != null;
        switch (NotificationRouting.route(t, found)) {
            case BOARD: {
                Intent intent = new Intent(getApplicationContext(), BoardActivity.class);
                intent.putExtra("game", game);
                startActivity(intent);
                break;
            }
            case HOME_GAME_GONE:
                Toast.makeText(this, R.string.game_no_longer_waiting, Toast.LENGTH_LONG).show();
                break;
            case INVITATIONS: {
                ExpandableListView list = findViewById(R.id.list);
                list.expandGroup(DashboardListAdapter.INVITATIONSGROUP);
                List<Game> invitations = player.getInvitations();
                for (int i = 0; id != null && invitations != null && i < invitations.size(); i++) {
                    if (id.equals(invitations.get(i).getGameID())) {
                        list.setSelectedChild(DashboardListAdapter.INVITATIONSGROUP, i, true);
                        break;
                    }
                }
                break;
            }
            case MESSAGE: {
                Intent intent = new Intent(getApplicationContext(), ReplyMessageActivity.class);
                intent.putExtra("message", message);
                startActivity(intent);
                break;
            }
            case LOBBY:
                startActivity(new Intent(getApplicationContext(), LobbyActivity.class));
                break;
            default:
                break;
        }
    }

    private static Game findGame(List<Game> games, String id) {
        if (games == null) return null;
        for (Game g : games) {
            if (id.equals(g.getGameID())) return g;
        }
        return null;
    }

    /** X1: pre-prompt (API 33+, once) or the "notifications are off" banner, after the first trigger. */
    private void updateNotificationUi() {
        if (isFinishing() || isDestroyed()) return;
        NotificationAsk.Action action = NotificationAsk.decide(Build.VERSION.SDK_INT,
                NotificationManagerCompat.from(this).areNotificationsEnabled(),
                NotificationAsk.isPending(this),
                NotificationAsk.isPrePromptShown(this),
                NotificationAsk.isBannerDismissed(this));
        if (action == NotificationAsk.Action.PRE_PROMPT) {
            NotificationAsk.markPrePromptShown(this);
            notifBanner.setVisibility(View.GONE);
            new AlertDialog.Builder(this)
                    .setTitle(R.string.notif_preprompt_title)
                    .setMessage(R.string.notif_preprompt_message)
                    .setPositiveButton(R.string.notif_turn_on, (d, w) -> {
                        if (Build.VERSION.SDK_INT >= 33) {
                            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                        }
                    })
                    .setNegativeButton(R.string.not_now, (d, w) -> updateNotificationUi())
                    .show();
        } else {
            notifBanner.setVisibility(action == NotificationAsk.Action.BANNER ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    protected void onPause() {
        commitPendingDecline();
        if (declineSnackbar != null) {
            declineSnackbar.dismiss();
            declineSnackbar = null;
        }
        sentIdsBeforeSend = InvitationOutcome.gameIds(player.getSentInvitations(), null);
        super.onPause();
        MyApplication.activityPaused();
        (MainActivity.this).unregisterReceiver(mMessageReceiver);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        MyApplication.setMainAlive(false);
        MyApplication.billing().detach(this);
        if (whosOnlineCancelable != null) {
            whosOnlineCancelable.cancel();
        }
        if (client != null) {
            client.shutdown();
        }
    }

    private void refreshPlayer() {
        boolean loadAvatars = PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_LOADAVATARS_KEY, false),
                showOnlyTB = PrefUtils.getBooleanFromPrefs(MainActivity.this, PrefUtils.PREFS_TBONLY_KEY, false);
        player.loadPlayer(listAdapter, loadAvatars, showOnlyTB, result -> {
            if (isFinishing() || isDestroyed()) return;
            swipeRefreshLayout.setRefreshing(false);
            if (result == PentePlayer.LoadResult.FAILED) showLoadError();
            if (result == PentePlayer.LoadResult.OK) highlightSentInvitation();
        });
    }

    private void showLoadError() {
        Snackbar.make(findViewById(R.id.list), R.string.err_load_games, Snackbar.LENGTH_LONG)
                .setAction(R.string.retry, v -> {
                    swipeRefreshLayout.setRefreshing(true);
                    refreshPlayer();
                }).show();
    }

    /** After sending an invitation, expands the sent group and selects the new row (open invitations and no match: nothing). */
    private void highlightSentInvitation() {
        String opponent = sentInvitationToHighlight;
        if (opponent == null) return;
        sentInvitationToHighlight = null;
        List<Game> sent = player.getSentInvitations();
        for (int i = 0; sent != null && i < sent.size(); i++) {
            Game g = sent.get(i);
            if (!sentIdsBeforeSend.contains(g.getGameID()) && opponent.equalsIgnoreCase(g.getOpponentName())) {
                ExpandableListView list = findViewById(R.id.list);
                list.expandGroup(DashboardListAdapter.SENTINVITATIONSGROUP);
                list.setSelectedChild(DashboardListAdapter.SENTINVITATIONSGROUP, i, true);
                return;
            }
        }
    }

    private void hideRowButtons(View row) {
        if (row == null) return;
        row.findViewById(R.id.acceptButton).setVisibility(View.GONE);
        row.findViewById(R.id.cancelButton).setVisibility(View.GONE);
        row.findViewById(R.id.declineButton).setVisibility(View.GONE);
        row.findViewById(R.id.blockButton).setVisibility(View.GONE);
    }

    private void acceptInvitation(String setID, String opponentName) {
        Set<String> before = InvitationOutcome.gameIds(player.getActiveGames(), player.getNonActiveGames());
        player.respondInvitation(setID, true, listAdapter, r -> {
            if (isFinishing() || isDestroyed()) return;
            View list = findViewById(R.id.list);
            if (r.isOk()) {
                // X1 trigger; this reply lands after onResume, so re-evaluate the ask here.
                NotificationAsk.markPending(MainActivity.this);
                updateNotificationUi();
                Game g = InvitationOutcome.findStartedGame(before, player.getActiveGames(), player.getNonActiveGames(), opponentName);
                Snackbar sb = Snackbar.make(list, getString(R.string.game_started_vs, opponentName), Snackbar.LENGTH_LONG);
                if (g != null) {
                    sb.setAction(R.string.open, v -> {
                        Intent intent = new Intent(getApplicationContext(), BoardActivity.class);
                        intent.putExtra("game", g);
                        startActivity(intent);
                    });
                }
                sb.show();
            } else {
                String text = r.kind == ServerReply.Kind.REJECTED
                        ? (r.serverText != null ? r.serverText : getString(R.string.err_other))
                        : getString(NetErrors.messageRes(r.error));
                Snackbar.make(list, text, Snackbar.LENGTH_INDEFINITE)
                        .setAction(R.string.retry, v -> acceptInvitation(setID, opponentName)).show();
            }
        });
    }

    private void scheduleDecline(Game inv) {
        commitPendingDecline();
        hideRowButtons(viewWithOpenButtons);
        final String id = inv.getGameID();
        pendingDeclineSetId = id;
        declineSnackbar = Snackbar.make(findViewById(R.id.list), R.string.invitation_declined, 5000)
                .setAction(R.string.undo, v -> {
                    if (id.equals(pendingDeclineSetId)) pendingDeclineSetId = null;
                })
                .addCallback(new Snackbar.Callback() {
                    @Override
                    public void onDismissed(Snackbar sb, int event) {
                        // Only commit this snackbar's own decline; a replaced snackbar's
                        // dismissal must not send the newer pending decline.
                        if (event != DISMISS_EVENT_ACTION && id.equals(pendingDeclineSetId)) commitPendingDecline();
                    }
                });
        declineSnackbar.show();
    }

    private void commitPendingDecline() {
        if (pendingDeclineSetId == null) return;
        final String id = pendingDeclineSetId;
        pendingDeclineSetId = null;
        sendDecline(id);
    }

    private void sendDecline(String id) {
        player.respondInvitation(id, false, listAdapter, r -> {
            if (isFinishing() || isDestroyed()) return;
            if (!r.isOk()) {
                String text = r.kind == ServerReply.Kind.REJECTED
                        ? (r.serverText != null ? r.serverText : getString(R.string.err_other))
                        : getString(NetErrors.messageRes(r.error));
                Snackbar.make(findViewById(R.id.list), text, Snackbar.LENGTH_INDEFINITE)
                        .setAction(R.string.retry, v -> sendDecline(id)).show();
            }
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.dashboard_menu, menu);

        ColorStateList tintList = Helpers.tintList(this);
        int livePlayers = player.getLivePlayers();
        MenuItem menuItem = menu.findItem(R.id.action_new_invitation);
        menuItem.setIcon(buildCounterDrawable(livePlayers, R.drawable.ic_play_arrow, tintList));
        menuItem = menu.findItem(R.id.live_games);
        menuItem.setIcon(buildCounterDrawable(livePlayers, R.drawable.lightning, null));

        menuItem = menu.findItem(R.id.action_show_stats);
        menuItem.setIconTintList(tintList);

        int onlineFollowing = player.getOnlineFollowingers();
        menuItem = menu.findItem(R.id.action_more);
        menuItem.setIcon(buildGreenCounterDrawable(onlineFollowing, R.drawable.ic_action_more, tintList));
        menuItem = menu.findItem(R.id.onlineUsers);
        menuItem.setIcon(buildGreenCounterDrawable(onlineFollowing, R.drawable.online_users, null));

        return true;
    }


    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
//            case R.id.action_settings:
//                // User chose the "Settings" item, show the app settings UI...
//                return true;

        if (id == R.id.action_new_invitation) {
            // User chose the "Favorite" action, mark the current item
            // as a favorite...
            return true;

        } else if (id == R.id.action_new_message) {
            // User chose the "Favorite" action, mark the current item
            // as a favorite...
            return true;

        } else if (id == R.id.action_show_stats) {

            return true;

        } else {
            // If we got here, the user's action was not recognized.
            // Invoke the superclass to handle it.
            return super.onOptionsItemSelected(item);

        }
    }

    public void ask2GetStarted() {
        Snackbar snackbar = Snackbar
                .make(findViewById(R.id.list), getString(R.string.nothing_to_see_here), Snackbar.LENGTH_LONG)
                .setAction(getString(R.string.post_now), view -> {
                    Intent intent = new Intent(getApplicationContext(), InvitationActivity.class);
                    startActivity(intent);
                });

        snackbar.show();
    }

    private void showWhosOnlinePopup(WhosOnlineListAdapter listAdapter, List<JsonModels.RoomEntry> rooms) {
        final Map<String, List<KothPlayer>> onlinePlayers = new HashMap<>();
        int total = 0;
        Map<String, String> onlinePlayerNames = new HashMap<>();
        if (rooms != null) {
            for (JsonModels.RoomEntry room : rooms) {
                List<KothPlayer> playersList = new ArrayList<>();
                if (room.players != null) {
                    for (JsonModels.OnlinePlayerEntry entry : room.players) {
                        KothPlayer kothPlayer = new KothPlayer(entry.name, String.valueOf(entry.rating), "", false, entry.tourneyWinner, entry.color, entry.nameEffect);
                        if (PentePlayer.loadAvatars && kothPlayer.getColor() != 0) {
                            this.player.addUserAvatar(kothPlayer.getName());
                        }
                        onlinePlayerNames.put(kothPlayer.getName(), "");
                        total = total + 1;
                        playersList.add(kothPlayer);
                    }
                }
                onlinePlayers.put(room.name, playersList);
            }
        }
        PentePlayer.setOnlinePlayerNames(onlinePlayerNames);
        listAdapter.setOnlinePlayers(onlinePlayers);
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        Point size = new Point(metrics.widthPixels, metrics.heightPixels);

        LayoutInflater inflater = (LayoutInflater) getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        // PopupWindow content: no parent at inflation time.
        @SuppressLint("InflateParams")
        View popUpView = inflater.inflate(R.layout.onlineusers_listview, null);
        final float scale = getResources().getDisplayMetrics().density;
        popupWindow = new PopupWindow(popUpView, size.x * 4 / 5, (int) ((30 + Math.min(Math.floor((((size.y / scale) * 2 / 3) / 44)) * 44, 30 + total * 44)) * scale), true);
        popupWindow.setBackgroundDrawable(AppCompatResources.getDrawable(MainActivity.this, R.drawable.border));
        ExpandableListView onlineUsersListView = popupWindow.getContentView().findViewById(R.id.onlineUsersListView);
        onlineUsersListView.setDividerHeight(0);
        onlineUsersListView.setAdapter(listAdapter);
        for (int i = 0; i < onlinePlayers.size(); i++) {
            onlineUsersListView.expandGroup(i);
        }
        onlineUsersListView.setOnGroupClickListener((parent, v, groupPosition, id) -> {
            return true; // This way the expander cannot be collapsed
        });
        onlineUsersListView.setOnChildClickListener((parent, v, groupPosition, childPosition, id) -> {
            KothPlayer onlinePlayer = onlinePlayers.get(listAdapter.sections.get(groupPosition)).get(childPosition);
            if (!listAdapter.sections.get(groupPosition).equals("Mobile")) {
                String url = PenteUrls.web("/gameServer/profile?viewName=" + onlinePlayer.getName());
                Intent intent = new Intent(MainActivity.this, WebViewActivity.class);
                intent.putExtra("url", url);
                startActivity(intent);

                return false;
            }
            if (player.getPlayerName().equals(onlinePlayer.getName())) {
                return false;
            }
            Intent intent = new Intent(getApplicationContext(), InvitationActivity.class);
            intent.putExtra("opponent", onlinePlayer.getName());
            startActivity(intent);

            return true;
        });

        popupWindow.setFocusable(true);
        popupWindow.setOutsideTouchable(true);
        popupWindow.showAtLocation(findViewById(R.id.list), Gravity.TOP, 0, 260);
        popupWindow.setOnDismissListener(() -> findViewById(R.id.list).setAlpha(1.0f));
        findViewById(R.id.list).setAlpha(0.05f);
    }

    // iconTint: tints only the black background icon, never the badge; toolbar items pass the
    // toolbar tint, submenu items (light popup in both modes) pass null to stay black.
    private Drawable buildCounterDrawable(int count, int backgroundImageId, ColorStateList iconTint) {
        LayoutInflater inflater = LayoutInflater.from(this);
        // Rendered off-screen into a Bitmap, never attached to a parent.
        @SuppressLint("InflateParams")
        View view = inflater.inflate(R.layout.counter_menu_item_layout, null);
        view.setBackgroundResource(backgroundImageId);
        view.setBackgroundTintList(iconTint);
        if (count == 0) {
            View counterTextPanel = view.findViewById(R.id.BadgeRelativeLayout);
            counterTextPanel.setVisibility(View.GONE);
        } else {
            TextView textView = view.findViewById(R.id.BadgeCount);
            textView.setText(String.valueOf(count));
        }
        view.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(view.getResources().getDisplayMetrics(), view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        view.draw(canvas);
        return new BitmapDrawable(getResources(), bitmap);
    }

    // iconTint: tints only the black background icon, never the badge; toolbar items pass the
    // toolbar tint, submenu items (light popup in both modes) pass null to stay black.
    private Drawable buildGreenCounterDrawable(int count, int backgroundImageId, ColorStateList iconTint) {
        LayoutInflater inflater = LayoutInflater.from(this);
        // Rendered off-screen into a Bitmap, never attached to a parent.
        @SuppressLint("InflateParams")
        View view = inflater.inflate(R.layout.counter_green_menu_item_layout, null);
        view.setBackgroundResource(backgroundImageId);
        view.setBackgroundTintList(iconTint);
        if (count == 0) {
            View counterTextPanel = view.findViewById(R.id.BadgeRelativeLayout);
            counterTextPanel.setVisibility(View.GONE);
        } else {
            TextView textView = view.findViewById(R.id.BadgeCount);
            textView.setText(String.valueOf(count));
        }
        view.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(view.getResources().getDisplayMetrics(), view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        view.draw(canvas);
        return new BitmapDrawable(getResources(), bitmap);
    }


    private void askForRating() {
        long currentTime = System.currentTimeMillis();
        long installDateLong = PrefUtils.getLongFromPrefs(this, PrefUtils.PREFS_INSTALLDATE_KEY, 0);
        if (installDateLong == 0) {
            installDateLong = currentTime;
            PrefUtils.saveLongToPrefs(this, PrefUtils.PREFS_INSTALLDATE_KEY, installDateLong);
            return;
        }
//        if (installDateLong  < currentTime) {
        if (installDateLong + 1000L * 3600 * 24 * 10 < currentTime) {
            long lastRated = PrefUtils.getLongFromPrefs(this, PrefUtils.PREFS_LASTRATED_KEY, 0);
            if (lastRated == 0 || lastRated + 1000L * 3600 * 24 * 120 < currentTime) {
                PrefUtils.saveLongToPrefs(this, PrefUtils.PREFS_LASTRATED_KEY, currentTime);
                RateThisApp.onCreate(this);
//        RateThisApp.showRateDialogIfNeeded(this);
                RateThisApp.showRateDialog(this);
            }
        }


    }

}
