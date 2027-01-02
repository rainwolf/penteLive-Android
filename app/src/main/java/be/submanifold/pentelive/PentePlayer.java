package be.submanifold.pentelive;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;

import androidx.core.os.ParcelCompat;

import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.net.ssl.HttpsURLConnection;

import be.submanifold.pente.rules.Variants;
import be.submanifold.pentelive.net.AuthedHttp;
import be.submanifold.pentelive.net.Forms;
import be.submanifold.pentelive.net.ServerReply;

/**
 * Created by waliedothman on 10/04/16.
 */
public class PentePlayer implements Parcelable {

    private static final String TAG = "PentePlayer";

    public static Boolean development = false;

    public static String mPlayerName = "";
    public static String mPassword = "";

    public static Boolean mShowAds = true;
    public static Boolean mSubscriber = false;
    public static Long parentPid = null;
    public static boolean isKid() { return parentPid != null; }
    /** True once the dashboard JSON for the current login has set {@link #parentPid} (or null for adults). */
    public static boolean kidStatusKnown = false;

    /**
     * Single source for outside-link gating: anyone not positively known to be a logged-in
     * non-kid (logged out, login screen, or status not loaded yet) is treated as a kid.
     */
    public static boolean shouldTreatAsKid() {
        return LinkPolicy.shouldTreatAsKid(isLoggedIn(), kidStatusKnown, isKid());
    }

    public static boolean isLoggedIn() {
        return mPlayerName != null && !mPlayerName.isEmpty()
                && mPassword != null && !mPassword.isEmpty();
    }
    public static Boolean dbAccess = false;
    private List<Game> mInvitations;
    private List<Game> mSentInvitations;
    private List<Game> mActiveGames;
    private List<Game> mNonActiveGames;
    private List<Game> mPublicInvitations;
    private List<Message> mMessages;
    private final List<RatingStat> mRatingStats;
    private List<KingOfTheHill> mHills;
    private List<Tournament> mTournaments;
    public static int myColor = 0;
    public static int nameEffectChoice = 0;
    public static boolean canChooseNameEffect = false;

    public static List<String> pendingAvatarChecks;
    public static Map<String, Bitmap> avatars;

    public static Map<String, String> onlinePlayerNames;

    public static boolean loadAvatars = false;
    public static boolean showOnlyTB = false;
    public static Boolean emailMe = false;
    public static Boolean personalizeAds = false;

    private int livePlayers;

    public int getLivePlayers() {
        return this.livePlayers;
    }

    private int onlineFollowingers;

    public int getOnlineFollowingers() {
        return onlineFollowingers;
    }

    private int tbRatings, tbHills;

    public int getTbRatings() {
        return tbRatings;
    }

    public int gettbHills() {
        return tbHills;
    }

    public PentePlayer(String playerName, String password) {
        mPlayerName = playerName;
        mPassword = password;
        this.mInvitations = new ArrayList<Game>();
        this.mSentInvitations = new ArrayList<Game>();
        this.mActiveGames = new ArrayList<Game>();
        this.mNonActiveGames = new ArrayList<Game>();
        this.mPublicInvitations = new ArrayList<Game>();
        this.mMessages = new ArrayList<Message>();
        this.mRatingStats = new ArrayList<RatingStat>();
        this.mTournaments = new ArrayList<Tournament>();
        this.mHills = new ArrayList<KingOfTheHill>();
        mShowAds = true;
        emailMe = true;
        personalizeAds = false;
        parentPid = null;
        kidStatusKnown = false;
        pendingAvatarChecks = new ArrayList<String>();
        avatars = new HashMap<String, Bitmap>();
        myColor = 0;
        nameEffectChoice = 0;
        canChooseNameEffect = false;
        livePlayers = 0;
        tbRatings = 0;
        tbHills = 0;
        onlinePlayerNames = new HashMap<>();
    }

    public String getPlayerName() {
        return mPlayerName;
    }

    public List<Game> getInvitations() {
        return this.mInvitations;
    }

    public List<Game> getSentInvitations() {
        return this.mSentInvitations;
    }

    public List<Game> getActiveGames() {
        return this.mActiveGames;
    }

    public List<Game> getNonActiveGames() {
        return this.mNonActiveGames;
    }

    public List<Game> getPublicInvitations() {
        return this.mPublicInvitations;
    }

    public List<Message> getMessages() {
        return this.mMessages;
    }

    public List<Tournament> getTournaments() {
        return this.mTournaments;
    }

    public Boolean isSubscriber() {
        return mSubscriber;
    }

    public List<RatingStat> getRatingStats() {
        return mRatingStats;
    }

    public List<KingOfTheHill> getHills() {
        return mHills;
    }

    public static Boolean hasDBAccess() {
        return dbAccess;
    }

    public static void markIfOnline(String name, SpannableStringBuilder attributedString) {
        if (onlinePlayerNames != null && onlinePlayerNames.containsKey(name)) {
            attributedString.append("  \u25CF");
            ForegroundColorSpan fcs = new ForegroundColorSpan(Color.GREEN);
            attributedString.setSpan(fcs, attributedString.length() - 1, attributedString.length(), Spannable.SPAN_INCLUSIVE_INCLUSIVE);
        }
    }

    public static void setOnlinePlayerNames(Map<String, String> onlinePlayerNames) {
        PentePlayer.onlinePlayerNames = onlinePlayerNames;
    }

    // serverColor arrives as e.g. "white (p1)" or "black (p2)". It is kept whole so the
    // move order survives (StoneSeat reads it); callers only test contains("white") / indexOf("white") == 0.
    private static String parseStoneColor(String serverColor) {
        return serverColor != null ? serverColor.trim() : "";
    }

    static List<Tournament> tournamentsFrom(JsonModels.IndexResponse json) {
        List<Tournament> out = new ArrayList<>();
        if (json.tournaments != null) {
            for (JsonModels.IndexResponse.TournamentEntry entry : json.tournaments) {
                // Tournament(game, name, tournamentID, round, tournamentState, date, registered)
                out.add(new Tournament(entry.gameName, entry.name,
                        String.valueOf(entry.eventId), String.valueOf(entry.numRounds),
                        String.valueOf(entry.status), entry.date, entry.registered));
            }
        }
        return out;
    }

    // package-private for unit tests; items with an unknown game id/name are skipped
    void populateGameLists(JsonModels.IndexResponse json) {
        // King of the Hill
        List<KingOfTheHill> newKOTH = new ArrayList<>();
        tbHills = 0;
        if (json.kingOfTheHill != null) {
            for (JsonModels.IndexResponse.KothEntry entry : json.kingOfTheHill) {
                if (!Variants.isKnownGameId(entry.gameId)) {
                    continue; // unknown/experimental game: skip, keep the rest
                }
                KingOfTheHill hill = new KingOfTheHill("", String.valueOf(entry.numPlayers),
                        entry.kingName, entry.amIMember, entry.iAmKing, entry.canChallenge,
                        String.valueOf(entry.gameId));
                if (hill.getGameId() > 50) {
                    tbHills += 1;
                }
                newKOTH.add(hill);
            }
        }
        this.mHills = newKOTH;

        // Rating Stats
        this.mRatingStats.clear();
        tbRatings = 0;
        if (json.ratingStats != null) {
            for (JsonModels.IndexResponse.RatingStatEntry entry : json.ratingStats) {
                if (!Variants.isKnownGameId(entry.gameId)) {
                    continue; // unknown/experimental game: skip, keep the rest
                }
                RatingStat ratingStat = new RatingStat(entry.gameName, String.valueOf(entry.rating),
                        entry.lastGameDate, String.valueOf(entry.totalGames),
                        String.valueOf(entry.tourneyWinner), String.valueOf(entry.gameId));
                if (ratingStat.getGameId() > 50) {
                    tbRatings += 1;
                }
                this.mRatingStats.add(ratingStat);
            }
        }

        // Invitations received
        List<Game> newInvitations = new ArrayList<>();
        if (json.invitationsReceived != null) {
            for (JsonModels.IndexResponse.InvitationEntry entry : json.invitationsReceived) {
                if (!Variants.isKnownGameType(entry.gameName)) {
                    continue; // unknown/experimental game: skip, keep the rest
                }
                Game game = new Game(String.valueOf(entry.setId), null, entry.gameName,
                        entry.opponentName, String.valueOf(entry.opponentRating), parseStoneColor(entry.color),
                        String.valueOf(entry.daysPerMove), entry.rated, null,
                        String.valueOf(entry.opponentColor), String.valueOf(entry.opponentTourneyWinner));
                game.setNameEffect(entry.opponentEffect);
                if (loadAvatars && game.getNameColor() != 0) {
                    addUserAvatar(game.getOpponentName());
                }
                newInvitations.add(game);
            }
        }
        this.mInvitations = newInvitations;

        // Invitations sent
        List<Game> newSentInvitations = new ArrayList<>();
        if (json.invitationsSent != null) {
            for (JsonModels.IndexResponse.InvitationEntry entry : json.invitationsSent) {
                if (!Variants.isKnownGameType(entry.gameName)) {
                    continue; // unknown/experimental game: skip, keep the rest
                }
                Game game = new Game(String.valueOf(entry.setId), null, entry.gameName,
                        entry.opponentName, String.valueOf(entry.opponentRating), parseStoneColor(entry.color),
                        String.valueOf(entry.daysPerMove), entry.rated, null,
                        String.valueOf(entry.opponentColor), String.valueOf(entry.opponentTourneyWinner));
                game.setNameEffect(entry.opponentEffect);
                if (loadAvatars && game.getNameColor() != 0) {
                    addUserAvatar(game.getOpponentName());
                }
                newSentInvitations.add(game);
            }
        }
        this.mSentInvitations = newSentInvitations;

        // Active games - my turn
        List<Game> newActive = new ArrayList<>();
        if (json.activeGamesMyTurn != null) {
            for (JsonModels.IndexResponse.GameEntry entry : json.activeGamesMyTurn) {
                if (!Variants.isKnownGameType(entry.gameName)) {
                    continue; // unknown/experimental game: skip, keep the rest
                }
                Game game = new Game(String.valueOf(entry.gid), null, entry.gameName,
                        entry.opponentName, String.valueOf(entry.opponentRating), parseStoneColor(entry.color),
                        entry.timeLeft, entry.rated, null,
                        String.valueOf(entry.opponentColor), String.valueOf(entry.opponentTourneyWinner));
                game.setNameEffect(entry.opponentEffect);
                if (loadAvatars && game.getNameColor() != 0) {
                    addUserAvatar(game.getOpponentName());
                }
                newActive.add(game);
            }
        }
        this.mActiveGames = newActive;

        // Active games - opponent's turn
        List<Game> newNonActive = new ArrayList<>();
        if (json.activeGamesOpponentTurn != null) {
            for (JsonModels.IndexResponse.GameEntry entry : json.activeGamesOpponentTurn) {
                if (!Variants.isKnownGameType(entry.gameName)) {
                    continue; // unknown/experimental game: skip, keep the rest
                }
                Game game = new Game(String.valueOf(entry.gid), null, entry.gameName,
                        entry.opponentName, String.valueOf(entry.opponentRating), parseStoneColor(entry.color),
                        entry.timeLeft, entry.rated, null,
                        String.valueOf(entry.opponentColor), String.valueOf(entry.opponentTourneyWinner));
                game.setNameEffect(entry.opponentEffect);
                if (loadAvatars && game.getNameColor() != 0) {
                    addUserAvatar(game.getOpponentName());
                }
                newNonActive.add(game);
            }
        }
        this.mNonActiveGames = newNonActive;

        // Open invitation games
        List<Game> newPublic = new ArrayList<>();
        if (json.openInvitationGames != null) {
            for (JsonModels.IndexResponse.OpenInvitationEntry entry : json.openInvitationGames) {
                if (!Variants.isKnownGameType(entry.gameName)) {
                    continue; // unknown/experimental game: skip, keep the rest
                }
                Game game = new Game(String.valueOf(entry.setId), null, entry.gameName,
                        entry.inviterName, String.valueOf(entry.inviterRating), parseStoneColor(entry.color),
                        String.valueOf(entry.daysPerMove), entry.rated, null,
                        String.valueOf(entry.inviterColor), String.valueOf(entry.inviterTourneyWinner));
                game.setNameEffect(entry.inviterEffect);
                if (loadAvatars && game.getNameColor() != 0) {
                    addUserAvatar(game.getOpponentName());
                }
                newPublic.add(game);
            }
        }
        this.mPublicInvitations = newPublic;
    }

    private void populateFromJson(JsonModels.IndexResponse json) {
        if (json == null || json.player == null) {
            return;
        }

        myColor = json.player.color;
        nameEffectChoice = json.player.nameEffectChoice;
        canChooseNameEffect = json.player.canChooseNameEffect;
        mShowAds = json.player.showAds;
        if (development) {
            mShowAds = true;
        }
        mSubscriber = json.player.subscriber;
        this.livePlayers = json.player.livePlayers;
        dbAccess = json.player.dbAccess;
        emailMe = json.player.emailMe;
        this.onlineFollowingers = json.player.onlineFollowing;
        personalizeAds = json.player.personalizeAds;
        parentPid = json.player.parentPid;
        kidStatusKnown = true;
        PrefUtils.saveBooleanToPrefs(MyApplication.getContext(), PrefUtils.PREFS_PERSONALIZEDADS_KEY, personalizeAds);

        populateGameLists(json);

        // Messages
        List<Message> newMessages = new ArrayList<>();
        if (json.messages != null) {
            for (JsonModels.IndexResponse.MessageEntry entry : json.messages) {
                Message message = new Message(String.valueOf(entry.mid), entry.from, entry.subject,
                        entry.date, entry.read ? "read" : "unread",
                        String.valueOf(entry.fromColor), String.valueOf(entry.fromTourneyWinner), entry.fromEffect);
                if (loadAvatars && message.getNameColor() != 0) {
                    addUserAvatar(message.getAuthor());
                }
                newMessages.add(message);
            }
        }
        this.mMessages = newMessages;

        // Tournaments
        this.mTournaments = tournamentsFrom(json);

        // Online players
        if (onlinePlayerNames == null) {
            onlinePlayerNames = new HashMap<>();
        }
        onlinePlayerNames.clear();
        if (json.onlinePlayers != null) {
            for (String name : json.onlinePlayers) {
                onlinePlayerNames.put(name, "");
            }
        }
    }

    public void addUserAvatar(String user) {
        if (pendingAvatarChecks != null && pendingAvatarChecks.contains(user)) {
            return;
        }
        if (pendingAvatarChecks == null) {
            pendingAvatarChecks = new ArrayList<String>();
        }
        pendingAvatarChecks.add(user);
        LoadAvatarTask avatarTask = new LoadAvatarTask(user);
        avatarTask.execute((Void) null);
    }

    /** SKIPPED: no load happened, or its result was discarded (no credentials, or a late reply for a previous account). */
    public enum LoadResult { OK, FAILED, SKIPPED }

    /** Called exactly once on every exit path of {@link #loadPlayer(DashboardListAdapter, boolean, boolean, LoadListener)}. */
    public interface LoadListener {
        void onLoaded(LoadResult result);
    }

    public interface ReplyListener {
        void onReply(ServerReply r);
    }

    public void loadPlayer(DashboardListAdapter listAdapter, boolean loadAvatars, boolean showOnlyTB) {
        loadPlayer(listAdapter, loadAvatars, showOnlyTB, null);
    }

    public void loadPlayer(DashboardListAdapter listAdapter, boolean loadAvatars, boolean showOnlyTB, LoadListener l) {
        PentePlayer.showOnlyTB = showOnlyTB;
        PentePlayer.loadAvatars = loadAvatars;
        if (mPassword == null || mPlayerName == null) {
            if (l != null) {
                l.onLoaded(LoadResult.SKIPPED);
            }
            return;
        }
        LoadPlayerTask loadTask = new LoadPlayerTask(mPlayerName, mPassword, listAdapter, l);
        loadTask.execute((Void) null);
    }

    /**
     * Reloads only the static subscriber flags other screens read (mSubscriber, dbAccess,
     * myColor, the name effect) from the dashboard JSON, e.g. after the server granted a Play purchase.
     * MainActivity's next onResume reloads the whole dashboard.
     */
    public static void reloadSubscriberFlags() {
        final String name = mPlayerName;
        if (name == null || name.isEmpty() || mPassword == null) {
            return;
        }
        new BackgroundTask<Void, JsonModels.IndexResponse.PlayerInfo>() {
            @Override
            protected JsonModels.IndexResponse.PlayerInfo doInBackground(Void... params) {
                try {
                    AuthedHttp http = AuthedHttp.shared();
                    AuthedHttp.Reply reply = http.postForm("/gameServer/mobile/json/index.jsp",
                            () -> Forms.encode("name", name, "password", http.passwordToken()));
                    JsonModels.IndexResponse json = new Gson().fromJson(reply.body, JsonModels.IndexResponse.class);
                    return json == null ? null : json.player;
                } catch (IOException | RuntimeException e) {
                    RedactingLog.e(TAG, "reloading subscriber flags failed", e);
                    return null;
                }
            }

            @Override
            protected void onPostExecute(JsonModels.IndexResponse.PlayerInfo player) {
                // On the main thread, where the screens read these flags.
                if (player != null) {
                    mSubscriber = player.subscriber;
                    dbAccess = player.dbAccess;
                    myColor = player.color;
                    nameEffectChoice = player.nameEffectChoice;
                    canChooseNameEffect = player.canChooseNameEffect;
                }
            }
        }.execute();
    }

    public void respondInvitation(String setID, boolean accept, DashboardListAdapter listAdapter) {
        respondInvitation(setID, accept, listAdapter, null);
    }

    public void respondInvitation(String setID, boolean accept, DashboardListAdapter listAdapter, ReplyListener l) {
        AcceptDeclineInvitationTask responseTask = new AcceptDeclineInvitationTask(setID, accept, listAdapter, l);
        responseTask.execute((Void) null);
    }

    public void cancelInvitation(String setID, DashboardListAdapter listAdapter) {
        CancelInvitationTask responseTask = new CancelInvitationTask(setID, listAdapter);
        responseTask.execute((Void) null);
    }

    protected PentePlayer(Parcel in) {
        mPlayerName = in.readString();
        mPassword = in.readString();
        byte mShowAdsVal = in.readByte();
        mShowAds = mShowAdsVal == 0x02 ? null : mShowAdsVal != 0x00;
        byte mSubscriberVal = in.readByte();
        mSubscriber = mSubscriberVal == 0x02 ? null : mSubscriberVal != 0x00;
        byte dbVal = in.readByte();
        dbAccess = dbVal == 0x02 ? null : dbVal != 0x00;
        byte emailVal = in.readByte();
        emailMe = emailVal == 0x02 ? null : emailVal != 0x00;
        byte personalizeAdsVal = in.readByte();
        personalizeAds = personalizeAdsVal == 0x02 ? null : personalizeAdsVal != 0x00;
        if (in.readByte() == 0x01) {
            mInvitations = new ArrayList<Game>();
            ParcelCompat.readList(in, mInvitations, Game.class.getClassLoader(), Game.class);
        } else {
            mInvitations = null;
        }
        if (in.readByte() == 0x01) {
            mSentInvitations = new ArrayList<Game>();
            ParcelCompat.readList(in, mSentInvitations, Game.class.getClassLoader(), Game.class);
        } else {
            mSentInvitations = null;
        }
        if (in.readByte() == 0x01) {
            mActiveGames = new ArrayList<Game>();
            ParcelCompat.readList(in, mActiveGames, Game.class.getClassLoader(), Game.class);
        } else {
            mActiveGames = null;
        }
        if (in.readByte() == 0x01) {
            mNonActiveGames = new ArrayList<Game>();
            ParcelCompat.readList(in, mNonActiveGames, Game.class.getClassLoader(), Game.class);
        } else {
            mNonActiveGames = null;
        }
        if (in.readByte() == 0x01) {
            mPublicInvitations = new ArrayList<Game>();
            ParcelCompat.readList(in, mPublicInvitations, Game.class.getClassLoader(), Game.class);
        } else {
            mPublicInvitations = null;
        }
        if (in.readByte() == 0x01) {
            mMessages = new ArrayList<Message>();
            ParcelCompat.readList(in, mMessages, Message.class.getClassLoader(), Message.class);
        } else {
            mMessages = null;
        }
        if (in.readByte() == 0x01) {
            mRatingStats = new ArrayList<RatingStat>();
            ParcelCompat.readList(in, mRatingStats, RatingStat.class.getClassLoader(), RatingStat.class);
        } else {
            mRatingStats = null;
        }
        if (in.readByte() == 0x01) {
            mTournaments = new ArrayList<Tournament>();
            ParcelCompat.readList(in, mTournaments, Tournament.class.getClassLoader(), Tournament.class);
        } else {
            mTournaments = null;
        }
        if (in.readByte() == 0x01) {
            mHills = new ArrayList<KingOfTheHill>();
            ParcelCompat.readList(in, mHills, KingOfTheHill.class.getClassLoader(), KingOfTheHill.class);
        } else {
            mHills = null;
        }
//        if (in.readByte() == 0x01) {
//            pendingAvatarChecks = new ArrayList<String>();
//            in.readList(pendingAvatarChecks, String.class.getClassLoader());
//        } else {
//            pendingAvatarChecks = null;
//        }
//        if (in.readByte() == 0x01) {
//            avatars = in.readHashMap(Bitmap.class.getClassLoader());
//        } else {
//            avatars = null;
//        }
        myColor = in.readInt();
        livePlayers = in.readInt();
        onlineFollowingers = in.readInt();
        tbRatings = in.readInt();
        tbHills = in.readInt();
        long kidParent = in.readLong();
        parentPid = kidParent == 0L ? null : kidParent;
        kidStatusKnown = in.readByte() == 0x01;
        nameEffectChoice = in.readInt();
        canChooseNameEffect = in.readByte() == 0x01;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mPlayerName);
        dest.writeString(mPassword);
        if (mShowAds == null) {
            dest.writeByte((byte) (0x02));
        } else {
            dest.writeByte((byte) (mShowAds ? 0x01 : 0x00));
        }
        if (mSubscriber == null) {
            dest.writeByte((byte) (0x02));
        } else {
            dest.writeByte((byte) (mSubscriber ? 0x01 : 0x00));
        }
        if (dbAccess == null) {
            dest.writeByte((byte) (0x02));
        } else {
            dest.writeByte((byte) (dbAccess ? 0x01 : 0x00));
        }
        if (emailMe == null) {
            dest.writeByte((byte) (0x02));
        } else {
            dest.writeByte((byte) (emailMe ? 0x01 : 0x00));
        }
        if (personalizeAds == null) {
            dest.writeByte((byte) (0x02));
        } else {
            dest.writeByte((byte) (personalizeAds ? 0x01 : 0x00));
        }
        if (mInvitations == null) {
            dest.writeByte((byte) (0x00));
        } else {
            dest.writeByte((byte) (0x01));
            dest.writeList(mInvitations);
        }
        if (mSentInvitations == null) {
            dest.writeByte((byte) (0x00));
        } else {
            dest.writeByte((byte) (0x01));
            dest.writeList(mSentInvitations);
        }
        if (mActiveGames == null) {
            dest.writeByte((byte) (0x00));
        } else {
            dest.writeByte((byte) (0x01));
            dest.writeList(mActiveGames);
        }
        if (mNonActiveGames == null) {
            dest.writeByte((byte) (0x00));
        } else {
            dest.writeByte((byte) (0x01));
            dest.writeList(mNonActiveGames);
        }
        if (mPublicInvitations == null) {
            dest.writeByte((byte) (0x00));
        } else {
            dest.writeByte((byte) (0x01));
            dest.writeList(mPublicInvitations);
        }
        if (mMessages == null) {
            dest.writeByte((byte) (0x00));
        } else {
            dest.writeByte((byte) (0x01));
            dest.writeList(mMessages);
        }
        if (mRatingStats == null) {
            dest.writeByte((byte) (0x00));
        } else {
            dest.writeByte((byte) (0x01));
            dest.writeList(mRatingStats);
        }
        if (mTournaments == null) {
            dest.writeByte((byte) (0x00));
        } else {
            dest.writeByte((byte) (0x01));
            dest.writeList(mTournaments);
        }
        if (mHills == null) {
            dest.writeByte((byte) (0x00));
        } else {
            dest.writeByte((byte) (0x01));
            dest.writeList(mHills);
        }
//        if (pendingAvatarChecks == null) {
//            dest.writeByte((byte) (0x00));
//        } else {
//            dest.writeByte((byte) (0x01));
//            dest.writeList(pendingAvatarChecks);
//        }
//        if (avatars == null) {
//            dest.writeByte((byte) (0x00));
//        } else {
//            dest.writeByte((byte) (0x01));
//            dest.writeMap(avatars);
//        }
        dest.writeInt(myColor);
        dest.writeInt(livePlayers);
        dest.writeInt(onlineFollowingers);
        dest.writeInt(tbRatings);
        dest.writeInt(tbHills);
        dest.writeLong(parentPid == null ? 0L : parentPid);
        dest.writeByte((byte) (kidStatusKnown ? 0x01 : 0x00));
        dest.writeInt(nameEffectChoice);
        dest.writeByte((byte) (canChooseNameEffect ? 0x01 : 0x00));
    }

    @SuppressWarnings("unused")
    public static final Parcelable.Creator<PentePlayer> CREATOR = new Parcelable.Creator<PentePlayer>() {
        @Override
        public PentePlayer createFromParcel(Parcel in) {
            return new PentePlayer(in);
        }

        @Override
        public PentePlayer[] newArray(int size) {
            return new PentePlayer[size];
        }
    };

    private class LoadAvatarTask extends BackgroundTask<Void, Boolean> {

        private final String mUsername;
        private Bitmap avatar;

        LoadAvatarTask(String username) {
            this.mUsername = username;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
                avatar = null;
                URL url = new URL("https://www.pente.org/gameServer/avatar?name=" + mUsername);
                HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
                connection.setDoInput(true);
                connection.connect();
                int responseCode = connection.getResponseCode();
                if (responseCode != 200) {
//                    System.out.println("response code for LoadAvatarTask was " + responseCode);
                    return false;
                }

                InputStream input = connection.getInputStream();
                avatar = BitmapFactory.decodeStream(input);


            } catch (IOException e1) {
                e1.printStackTrace();
                return false;
            }

            // TODO: register the new account here.
            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {
            if (avatar != null) {
                if (avatars == null) {
                    avatars = new HashMap<String, Bitmap>();
                }
                avatars.put(mUsername, avatar);
            }

        }

        @Override
        protected void onCancelled() {
        }
    }


    private class LoadPlayerTask extends BackgroundTask<Void, Boolean> {

        private final String mUsername, mPassword;
        private final DashboardListAdapter listAdapter;
        private final LoadListener listener;
        private boolean stale;

        LoadPlayerTask(String username, String password, DashboardListAdapter listAdapter, LoadListener listener) {
            this.mUsername = username;
            this.mPassword = password;
            this.listAdapter = listAdapter;
            this.listener = listener;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
                AuthedHttp http = AuthedHttp.shared();
                // index.jsp ignores the session and authenticates from its own name/password
                // parameters. It also accepts the server-encrypted password, which is the value of
                // the password2 login cookie, so the plaintext is not sent again.
                AuthedHttp.Reply reply = http.postForm("/gameServer/mobile/json/index.jsp",
                        () -> Forms.encode("name", mUsername, "password", http.passwordToken()));

                Gson gson = new Gson();
                JsonModels.IndexResponse json = gson.fromJson(reply.body, JsonModels.IndexResponse.class);
                if (json == null || json.player == null) {
                    return false;
                }

                // A late response for a previous account must not overwrite the current login's state.
                if (!mUsername.equals(mPlayerName)) {
                    stale = true;
                    return false;
                }
                populateFromJson(json);

            } catch (IOException e1) {
                RedactingLog.e(TAG, "loading the player failed", e1);
                return false;
            }

            // TODO: register the new account here.
            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {

            if (success) {
                listAdapter.updateList();
            }
            if (listener != null) {
                listener.onLoaded(stale ? LoadResult.SKIPPED : success ? LoadResult.OK : LoadResult.FAILED);
            }
        }

        @Override
        protected void onCancelled() {
        }
    }

    private class AcceptDeclineInvitationTask extends BackgroundTask<Void, ServerReply> {

        private final String mSetID;
        private final boolean accept;
        private final DashboardListAdapter listAdapter;
        private final ReplyListener listener;


        AcceptDeclineInvitationTask(String setID, boolean accept, DashboardListAdapter listAdapter, ReplyListener listener) {
            this.mSetID = setID;
            this.accept = accept;
            this.listAdapter = listAdapter;
            this.listener = listener;
        }

        @Override
        protected ServerReply doInBackground(Void... params) {

            try {
                String command = this.accept ? "Accept" : "Decline";
                AuthedHttp.Reply reply = AuthedHttp.shared().getAllowingErrors(
                        "/gameServer/tb/replyInvitation?mobile=&inviteeMessage=&command=" + command + "&sid=" + mSetID);
                return ServerReply.fromMobileReply(reply.code, reply.body);
            } catch (IOException e1) {
                RedactingLog.e(TAG, "replying to the invitation failed", e1);
                return ServerReply.network(e1);
            }
        }

        @Override
        protected void onPostExecute(final ServerReply result) {
            // The listener fires after the reload, so a started game is already in the lists.
            loadPlayer(listAdapter, loadAvatars, showOnlyTB, loadResult -> {
                if (listener != null) {
                    listener.onReply(result);
                }
            });
        }

        @Override
        protected void onCancelled() {
        }
    }

    private class CancelInvitationTask extends BackgroundTask<Void, Boolean> {

        private final String mSetID;
        private final DashboardListAdapter listAdapter;


        CancelInvitationTask(String setID, DashboardListAdapter listAdapter) {
            this.mSetID = setID;
            this.listAdapter = listAdapter;
        }

        @Override
        protected Boolean doInBackground(Void... params) {

            try {
                AuthedHttp.shared().get("/gameServer/tb/cancelInvitation?mobile=&command=Cancel&sid=" + mSetID);


            } catch (IOException e1) {
                RedactingLog.e(TAG, "cancelling the invitation failed", e1);
                return false;
            }

            // TODO: register the new account here.
            return true;
        }

        @Override
        protected void onPostExecute(final Boolean success) {
            loadPlayer(listAdapter, loadAvatars, showOnlyTB);
        }

        @Override
        protected void onCancelled() {
        }
    }

}