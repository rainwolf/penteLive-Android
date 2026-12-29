package be.submanifold.pentelive;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;
import android.text.style.ImageSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseExpandableListAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

/**
 * Created by waliedothman on 11/04/16.
 */
public class DashboardListAdapter extends BaseExpandableListAdapter {

    public static final int MESSAGESGROUP = 0;
    public static final int INVITATIONSGROUP = 1;
    public static final int ACTIVEGAMESGROUP = 2;
    public static final int PUBLICINVITATIONSGROUP = 3;
    public static final int SENTINVITATIONSGROUP = 6;
    public static final int NONACTIVEGAMESGROUP = 7;
    public static final int TOURNAMENTGROUP = 5;
    public static final int KOTHGROUP = 4;


    PentePlayer playerData;
    private LayoutInflater inflater;
    private Activity activity;
    private boolean asked2GetStarted;

    private final String messagesStr;
    private final String invitationsStr;
    private final String activeGamesStr;
    private final String publicInvitationsStr;
    private final String sentInvitationsStr;
    private final String nonActiveGamesStr;
    private final String tournamentStr;
    private final String kothStr;
    private final Context ctx;

    public DashboardListAdapter(PentePlayer player) {
        this.playerData = player;
        asked2GetStarted = false;
        ctx = MyApplication.getContext();
        messagesStr = ctx.getString(R.string.messages);
        invitationsStr = ctx.getString(R.string.invitations);
        activeGamesStr = ctx.getString(R.string.activegames);
        publicInvitationsStr = ctx.getString(R.string.publicinvitations);
        sentInvitationsStr = ctx.getString(R.string.sentinvitations);
        nonActiveGamesStr = ctx.getString(R.string.nonactivegames);
        tournamentStr = ctx.getString(R.string.tournaments);
        kothStr = ctx.getString(R.string.kingofthehill);


//        player.loadPlayer();
    }

    public void setInflater(LayoutInflater inflater, Activity activity) {
        this.inflater = inflater;
        this.activity = activity;
    }

    @Override
    public int getGroupCount() {
        return 8;
    }

    @Override
    public int getChildrenCount(int groupPosition) {
        int count;
        switch (groupPosition) {
            case MESSAGESGROUP:
                count = playerData.getMessages().size();
                break;
            case INVITATIONSGROUP:
                count = playerData.getInvitations().size();
                break;
            case ACTIVEGAMESGROUP:
                count = playerData.getActiveGames().size();
                break;
            case PUBLICINVITATIONSGROUP:
                count = playerData.getPublicInvitations().size();
                break;
            case SENTINVITATIONSGROUP:
                count = playerData.getSentInvitations().size();
                break;
            case NONACTIVEGAMESGROUP:
                count = playerData.getNonActiveGames().size();
                break;
            case TOURNAMENTGROUP:
                count = playerData.getTournaments().size();
                break;
            case KOTHGROUP:
                if (PentePlayer.showOnlyTB) {
                    count = playerData.gettbHills();
                } else {
                    count = playerData.getHills().size();
                }
                break;
            default:
                count = 0;
                break;
        }
        return count;
    }

    @Override
    public Object getGroup(int groupPosition) {
        return null;
    }

    @Override
    public Object getChild(int groupPosition, int childPosition) {
        return null;
    }

    @Override
    public long getGroupId(int groupPosition) {
        return 0;
    }

    @Override
    public long getChildId(int groupPosition, int childPosition) {
        return 0;
    }

    @Override
    public boolean hasStableIds() {
        return false;
    }


    // Null root kept: with the list as root, dashboardgroup_layout's fixed 30dp height would replace the list's
    // default wrap_content height.
    @SuppressLint("InflateParams")
    @Override
    public View getGroupView(int groupPosition, boolean isExpanded, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.dashboardgroup_layout, null);
        }
        int bg = ContextCompat.getColor(activity, R.color.britishracinggreen);
        String title;
        switch (groupPosition) {
            case MESSAGESGROUP:
                title = messagesStr + " (" + playerData.getMessages().size() + ")";
                for (Message message : playerData.getMessages()) {
                    if (message.getUnread().indexOf("unread") > -1) {
                        bg = ContextCompat.getColor(activity, R.color.orangeDash);
                        break;
                    }
                }
                break;
            case INVITATIONSGROUP:
                title = invitationsStr + " (" + playerData.getInvitations().size() + ")";
                if (!playerData.getInvitations().isEmpty()) {
                    bg = ContextCompat.getColor(activity, R.color.orangeDash);
                }
                break;
            case ACTIVEGAMESGROUP:
                title = activeGamesStr + " (" + playerData.getActiveGames().size() + ")";
                if (!playerData.getActiveGames().isEmpty()) {
                    bg = ContextCompat.getColor(activity, R.color.orangeDash);
                }
                break;
            case PUBLICINVITATIONSGROUP:
                int kothInvitations = 0;
                for (Game game : playerData.getPublicInvitations()) {
                    if (game.getRatedNot().equals("KotH")) {
                        kothInvitations += 1;
                    }

                }
                if (kothInvitations == 0) {
                    title = publicInvitationsStr + " (" + playerData.getPublicInvitations().size() + ")";
                } else {
                    title = publicInvitationsStr + " (" + (playerData.getPublicInvitations().size() - kothInvitations)
                            + " + " + kothInvitations + " KotH)";
                }
                break;
            case SENTINVITATIONSGROUP:
                title = sentInvitationsStr + " (" + playerData.getSentInvitations().size() + ")";
                break;
            case NONACTIVEGAMESGROUP:
                title = nonActiveGamesStr + " (" + playerData.getNonActiveGames().size() + ")";
                break;
            case TOURNAMENTGROUP:
                title = tournamentStr + " (" + playerData.getTournaments().size() + ")";
                break;
            case KOTHGROUP:
                title = kothStr + " (" + playerData.getHills().size() + ")";
                int hills = 0;
                for (KingOfTheHill player : playerData.getHills()) {
                    if (player.isKing()) {
                        hills += 1;
                    }
                }
                int totalHills = 0;
                if (PentePlayer.showOnlyTB) {
                    totalHills = playerData.gettbHills();
                } else {
                    totalHills = playerData.getHills().size();
                }

                if (hills > 0) {
                    bg = ContextCompat.getColor(activity, R.color.orangeDash);
                    title = kothStr + " (" + hills + "/" + totalHills + ")";
                }
                break;
            default:
                title = "uh-oh";
                break;
        }
        convertView.setBackgroundColor(bg);
        int fg = bg == ContextCompat.getColor(activity, R.color.orangeDash)
                ? ContextCompat.getColor(activity, R.color.header_text_on_orange) : Color.WHITE;
        ((TextView) convertView.findViewById(R.id.textView)).setTextColor(fg);
        ((TextView) convertView.findViewById(R.id.collapsedText)).setTextColor(fg);
        ((TextView) convertView.findViewById(R.id.textView)).setText(title);
        String collapsedStr = "(+)";
        if (isExpanded) {
            collapsedStr = "(-)";
        }
        ((TextView) convertView.findViewById(R.id.collapsedText)).setText(collapsedStr);

        return convertView;
    }

    private void useHighlightTextColor(TextView nameTextView, TextView detailTextView, TextView ratingTextView) {
        int textColor = ContextCompat.getColor(activity, R.color.row_highlight_text);
        nameTextView.setTextColor(textColor);
        detailTextView.setTextColor(textColor);
        ratingTextView.setTextColor(textColor);
    }

    // Null root kept: with the list as root, dashboardrow_layout's ?android:attr/listPreferredItemHeight height would
    // replace the list's default wrap_content height.
    @SuppressLint("InflateParams")
    @Override
    public View getChildView(int groupPosition, int childPosition, boolean isLastChild, View convertView, ViewGroup parent) {

        if (convertView == null) {
            convertView = inflater.inflate(R.layout.dashboardrow_layout, null);
        }
        convertView.findViewById(R.id.acceptButton).setVisibility(View.GONE);
        convertView.findViewById(R.id.declineButton).setVisibility(View.GONE);
        convertView.findViewById(R.id.blockButton).setVisibility(View.GONE);
        convertView.findViewById(R.id.cancelButton).setVisibility(View.GONE);
        convertView.findViewById(R.id.ratingText).setVisibility(View.VISIBLE);
        convertView.findViewById(R.id.ratingColorText).setVisibility(View.VISIBLE);
        TextView nameTextView = convertView.findViewById(R.id.nameText);
        TextView detailTextView = convertView.findViewById(R.id.detailText);
        TextView ratingTextView = convertView.findViewById(R.id.ratingText);
        convertView.setBackground(null);
        int primaryColor = Helpers.getResourceColor(activity, R.color.colorPrimary);
        nameTextView.setTextColor(primaryColor);
        detailTextView.setTextColor(primaryColor);
        ratingTextView.setTextColor(primaryColor);

        nameTextView.setText("");
        nameTextView.setContentDescription(null);
        detailTextView.setText("");
        ratingTextView.setText("");
        convertView.findViewById(R.id.ratingColorText).setVisibility(View.VISIBLE);
        ((TextView) convertView.findViewById(R.id.ratingColorText)).setText("");
        String mainText, ratingText = "", detailText = "";
        int crown = 0, color = 0, effect = 0;
        String rowId = "";
        Game game = null;
        Message message = null;
        Tournament tournament = null;
        KingOfTheHill hill = null;
        switch (groupPosition) {
            case MESSAGESGROUP:
                message = playerData.getMessages().get(childPosition);
                break;
            case INVITATIONSGROUP:
                game = playerData.getInvitations().get(childPosition);
                break;
            case ACTIVEGAMESGROUP:
                game = playerData.getActiveGames().get(childPosition);
                break;
            case PUBLICINVITATIONSGROUP:
                game = playerData.getPublicInvitations().get(childPosition);
                break;
            case SENTINVITATIONSGROUP:
                game = playerData.getSentInvitations().get(childPosition);
                break;
            case NONACTIVEGAMESGROUP:
                game = playerData.getNonActiveGames().get(childPosition);
                break;
            case TOURNAMENTGROUP:
                tournament = playerData.getTournaments().get(childPosition);
                break;
            case KOTHGROUP:
                hill = playerData.getHills().get(childPosition);
                break;
            default:
                mainText = "uh-oh";
                detailText = "uh-oh";
                break;
        }
        if (groupPosition == MESSAGESGROUP) {
            mainText = message.getAuthor();
            detailText = message.getSubject();
            crown = message.getCrown();
            color = message.getNameColor();
            effect = message.getNameEffect();
            rowId = "message " + message.getMessageID();
        } else if (groupPosition == KOTHGROUP) {
            mainText = "\u2B24  " + hill.getGame();
            crown = 0;
            if (hill.isKing()) {
                crown = 4;
            }
            if (hill.getCurrentKing().isEmpty()) {
                detailText = ctx.getString(R.string.number_of_players, hill.getNumPlayers());
            } else {
                detailText = ctx.getString(R.string.players_ruled_by, hill.getNumPlayers(), hill.getCurrentKing());
            }
            color = 0;
        } else if (groupPosition == TOURNAMENTGROUP) {
            convertView.findViewById(R.id.ratingColorText).setVisibility(View.GONE);
            mainText = tournament.statusGlyph() + "  " + tournament.getName();
            if (tournament.getTournamentState().equals("1")) {
                detailText = ctx.getString(R.string.registration_open_until, tournament.getDate());
            } else if (tournament.getTournamentState().equals("2")) {
                detailText = ctx.getString(R.string.registration_closed, tournament.getDate());
            } else {
                detailText = ctx.getString(R.string.tournament_started, tournament.getRound());
            }
            ratingText = "(" + tournament.getGame() + ")";
            crown = 0;
            color = 0;
            if (tournament.isRegistered()) {
                nameTextView.setContentDescription(tournament.getName() + ", " + ctx.getString(R.string.tournament_signed_up));
            }
        } else {
            mainText = game.getOpponentName();
            crown = game.getCrown();
            color = game.getNameColor();
            effect = game.getNameEffect();
            rowId = (groupPosition == ACTIVEGAMESGROUP || groupPosition == NONACTIVEGAMESGROUP ? "game " : "invitation ") + game.getGameID();
            detailText = game.getGameType() + " (" + game.getLocalizedRatedNot() + ") - " + game.getLocalizedTime();
            ratingText = game.getOpponentRating();
        }
        if ((groupPosition == INVITATIONSGROUP || groupPosition == SENTINVITATIONSGROUP || groupPosition == PUBLICINVITATIONSGROUP) && game.getRatedNot().contains("Not ")) {
            String colorWord = game.getMyColor().indexOf("white") == 0 ? ctx.getString(R.string.white) : ctx.getString(R.string.black);
            int order = StoneSeat.moveOrder(game.getMyColor());
            String colorStr = order == 0 ? colorWord
                    : ctx.getString(R.string.you_play_color_order, colorWord, ctx.getString(order == 1 ? R.string.move_order_1st : R.string.move_order_2nd));
            detailText = game.getGameType() + " (" + game.getLocalizedRatedNot() + ", " + colorStr + ") - " + game.getLocalizedTime();
        }
        if (groupPosition == ACTIVEGAMESGROUP || groupPosition == NONACTIVEGAMESGROUP ||
                groupPosition == INVITATIONSGROUP || groupPosition == SENTINVITATIONSGROUP ||
                groupPosition == PUBLICINVITATIONSGROUP || groupPosition == MESSAGESGROUP) {
            ImageView imgVw = convertView.findViewById(R.id.imageView);
            imgVw.setVisibility(View.VISIBLE);
            imgVw.setAlpha(1f);
            Bitmap avatar = null;
            if (PentePlayer.loadAvatars && PentePlayer.avatars != null) {
                if (groupPosition == MESSAGESGROUP) {
                    avatar = PentePlayer.avatars.get(message.getAuthor());
                } else {
                    avatar = PentePlayer.avatars.get(game.getOpponentName());
                }
            }
            if (groupPosition == MESSAGESGROUP && message.unread()) {
                convertView.setBackgroundColor(ContextCompat.getColor(activity, R.color.row_highlight));
                imgVw.setImageResource(R.drawable.unread);
                useHighlightTextColor(nameTextView, detailTextView, ratingTextView);
            } else if (avatar != null) {
                imgVw.setImageBitmap(avatar);
            } else if (PentePlayer.loadAvatars && (groupPosition == INVITATIONSGROUP || groupPosition == SENTINVITATIONSGROUP || groupPosition == PUBLICINVITATIONSGROUP)) {
                imgVw.setAlpha(0.05f);
                imgVw.setImageResource(R.drawable.ic_action_android);
            } else if (groupPosition == ACTIVEGAMESGROUP || groupPosition == NONACTIVEGAMESGROUP) {
                if (game.getMyColor().contains("white")) {
                    imgVw.setImageResource(R.drawable.white_stone);
                } else {
                    imgVw.setImageResource(R.drawable.black_stone);
                }
            } else {
                imgVw.setVisibility(View.GONE);
            }
        } else {
            convertView.findViewById(R.id.imageView).setVisibility(View.GONE);
        }
        if (groupPosition == SENTINVITATIONSGROUP) {
            convertView.findViewById(R.id.ratingText).setVisibility(View.GONE);
            convertView.findViewById(R.id.ratingColorText).setVisibility(View.GONE);
            if (game.getRatedNot().contains("KotH")) {
                convertView.setBackgroundColor(ContextCompat.getColor(activity, R.color.row_highlight));
                useHighlightTextColor(nameTextView, detailTextView, ratingTextView);
            }
        }
        if (groupPosition == INVITATIONSGROUP) {
            if (game.getRatedNot().contains("KotH")) {
                convertView.setBackgroundColor(ContextCompat.getColor(activity, R.color.row_highlight));
                useHighlightTextColor(nameTextView, detailTextView, ratingTextView);
            }
        }
        if (groupPosition == PUBLICINVITATIONSGROUP) {
            if (game.getRatedNot().contains("KotH")) {
                convertView.setBackgroundColor(ContextCompat.getColor(activity, R.color.row_highlight));
                useHighlightTextColor(nameTextView, detailTextView, ratingTextView);
            } else if (game.getRatedNot().contains(", beginner")) {
                convertView.setBackgroundColor(ContextCompat.getColor(activity, R.color.row_highlight_beginner));
                useHighlightTextColor(nameTextView, detailTextView, ratingTextView);
            }
        }
        if (groupPosition == ACTIVEGAMESGROUP || groupPosition == NONACTIVEGAMESGROUP) {
            if (game.getRatedNot().contains("Tournament")) {
                convertView.setBackgroundColor(ContextCompat.getColor(activity, R.color.row_highlight));
                useHighlightTextColor(nameTextView, detailTextView, ratingTextView);
            }
        }
        if (groupPosition == KOTHGROUP && hill.isKing()) {
            convertView.setBackgroundColor(ContextCompat.getColor(activity, R.color.row_highlight));
            useHighlightTextColor(nameTextView, detailTextView, ratingTextView);
        }
        int rowBg = convertView.getBackground() instanceof android.graphics.drawable.ColorDrawable
                ? ((android.graphics.drawable.ColorDrawable) convertView.getBackground()).getColor()
                : NameStyle.themeBackground(activity);
        SpannableStringBuilder sb = NameStyle.colored(mainText, NameStyle.readable(activity, color, rowBg));
        if (groupPosition == TOURNAMENTGROUP) {
            ForegroundColorSpan fcs = new ForegroundColorSpan(Color.GREEN);
            if (tournament.getTournamentState().equals("1") || tournament.getTournamentState().equals("2")) {
                fcs = new ForegroundColorSpan(ContextCompat.getColor(activity, R.color.orange));
            }
            sb.setSpan(fcs, 0, 1, Spannable.SPAN_INCLUSIVE_INCLUSIVE);
        }
        if (groupPosition == KOTHGROUP) {
            ForegroundColorSpan fcs = new ForegroundColorSpan(Color.GREEN);
            if (!hill.isMember()) {
                fcs = new ForegroundColorSpan(ContextCompat.getColor(activity, R.color.orange));
            }
            sb.setSpan(fcs, 0, 1, Spannable.SPAN_INCLUSIVE_INCLUSIVE);
        }
        NameStyle.appendCrown(activity, sb, crown, nameTextView);
        detailTextView.setText(detailText);

        PentePlayer.markIfOnline(mainText, sb);
        NameEffects.setText(parent, nameTextView, sb, mainText.length(), effect, rowId + " " + mainText);
        if (groupPosition == KOTHGROUP && hill.getCurrentKing().length() > 1) {
            sb = new SpannableStringBuilder(detailText);
            Drawable crownIcon = ContextCompat.getDrawable(activity, R.drawable.kothcrown);
            crownIcon.setBounds(0, 0, detailTextView.getLineHeight() * 2 / 3, detailTextView.getLineHeight() * 2 / 3);
            sb.append("   ").setSpan(new ImageSpan(crownIcon, ImageSpan.ALIGN_BASELINE), sb.length() - 1, sb.length(), 0);
            detailTextView.setText(sb);
        }
        if (!mainText.contains("Anyone")) {
            ((TextView) convertView.findViewById(R.id.ratingText)).setText(ratingText);
            if (groupPosition != MESSAGESGROUP && groupPosition != TOURNAMENTGROUP && groupPosition != KOTHGROUP) {
                sb = new SpannableStringBuilder("\u25A0");
                int ratingInt = Integer.parseInt(ratingText);
                ForegroundColorSpan ratingColor = null;
                new ForegroundColorSpan(color);
                if (ratingInt >= 1900) {
                    ratingColor = new ForegroundColorSpan(Color.RED);
                } else if (ratingInt >= 1700) {
                    ratingColor = new ForegroundColorSpan(Color.rgb((int) (0.98 * 255), (int) (0.96 * 255), (int) (0.03 * 255)));
                } else if (ratingInt >= 1400) {
                    ratingColor = new ForegroundColorSpan(Color.BLUE);
                } else if (ratingInt >= 1000) {
                    ratingColor = new ForegroundColorSpan(Color.rgb(30, 130, 76));
                } else {
                    ratingColor = new ForegroundColorSpan(Color.GRAY);
                }
                sb.setSpan(ratingColor, 0, 1, Spannable.SPAN_INCLUSIVE_INCLUSIVE);
                ((TextView) convertView.findViewById(R.id.ratingColorText)).setText(sb);
            }
        }
        return convertView;
    }

    @Override
    public boolean isChildSelectable(int groupPosition, int childPosition) {
        return true;
    }


    @Override
    public void onGroupCollapsed(int groupPosition) {
        switch (groupPosition) {
            case MESSAGESGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_MESSAGES_COLLAPSED_KEY, true);
                break;
            case INVITATIONSGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_INVITATIONS_COLLAPSED_KEY, true);
                break;
            case ACTIVEGAMESGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_ACTIVEGAMES_COLLAPSED_KEY, true);
                break;
            case PUBLICINVITATIONSGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_PUBLICINVITATIONS_COLLAPSED_KEY, true);
                break;
            case SENTINVITATIONSGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_SENTINVITATIONS_COLLAPSED_KEY, true);
                break;
            case NONACTIVEGAMESGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_NONACTIVEGAMES_COLLAPSED_KEY, true);
                break;
            case TOURNAMENTGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_TOURNAMENTS_COLLAPSED_KEY, true);
                break;
            case KOTHGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_KOTH_COLLAPSED_KEY, true);
                break;
        }
        super.onGroupCollapsed(groupPosition);
    }

    @Override
    public void onGroupExpanded(int groupPosition) {
        switch (groupPosition) {
            case MESSAGESGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_MESSAGES_COLLAPSED_KEY, false);
                break;
            case INVITATIONSGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_INVITATIONS_COLLAPSED_KEY, false);
                break;
            case ACTIVEGAMESGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_ACTIVEGAMES_COLLAPSED_KEY, false);
                break;
            case PUBLICINVITATIONSGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_PUBLICINVITATIONS_COLLAPSED_KEY, false);
                break;
            case SENTINVITATIONSGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_SENTINVITATIONS_COLLAPSED_KEY, false);
                break;
            case NONACTIVEGAMESGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_NONACTIVEGAMES_COLLAPSED_KEY, false);
                break;
            case TOURNAMENTGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_TOURNAMENTS_COLLAPSED_KEY, false);
                break;
            case KOTHGROUP:
                PrefUtils.saveBooleanToPrefs(activity, PrefUtils.PREFS_KOTH_COLLAPSED_KEY, false);
                break;
        }
        super.onGroupExpanded(groupPosition);
    }

    public void updateList() {
        notifyDataSetChanged();

        activity.invalidateOptionsMenu();

        if (!asked2GetStarted && (playerData.getActiveGames().isEmpty()) && (playerData.getNonActiveGames().isEmpty()) && (playerData.getSentInvitations().isEmpty())) {
            asked2GetStarted = true;
            ((MainActivity) activity).ask2GetStarted();
        }
    }
}
