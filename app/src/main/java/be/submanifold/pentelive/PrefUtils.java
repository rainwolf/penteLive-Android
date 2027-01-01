package be.submanifold.pentelive;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public class PrefUtils {
    public static final String PREFS_LOGIN_USERNAME_KEY = "__USERNAME__";
    public static final String PREFS_LOGIN_PASSWORD_KEY = "__PASSWORD__";
    public static final String PREFS_MESSAGES_COLLAPSED_KEY = "__MESSAGESCOLLAPSED__";
    public static final String PREFS_INVITATIONS_COLLAPSED_KEY = "__INVITATIONSCOLLAPSED__";
    public static final String PREFS_ACTIVEGAMES_COLLAPSED_KEY = "__ACTIVEGAMESCOLLAPSED__";
    public static final String PREFS_PUBLICINVITATIONS_COLLAPSED_KEY = "__PUBLICINVITATIONSCOLLAPSED__";
    public static final String PREFS_SENTINVITATIONS_COLLAPSED_KEY = "__SENTINVITATIONSCOLLAPSED__";
    public static final String PREFS_NONACTIVEGAMES_COLLAPSED_KEY = "__NONACTIVEGAMESCOLLAPSED__";
    public static final String PREFS_TOURNAMENTS_COLLAPSED_KEY = "__TOURNAMENTSCOLLAPSED__";
    public static final String PREFS_KOTH_COLLAPSED_KEY = "__KOTHCOLLAPSED__";
    public static final String PREFS_OPENINVITATIONCREDIT_KEY = "__OPENINVITATIONCREDIT__";
    public static final String PREFS_AUTOCOMPLETEPLAYERS_KEY = "__AUTOCOMPLETEPLAYERS__";
    public static final String PREFS_AUTOLOGIN_KEY = "__AUTOLOGIN__";
    public static final String PREFS_INVITATIONGAME_KEY = "__INVITATIONGAME__";
    public static final String PREFS_INVITATIONDAYS_KEY = "__INVITATIONDAYS__";
    public static final String PREFS_INVITATIONRESTRICTION_KEY = "__INVITATIONRESTRICTION__";
    public static final String PREFS_TOKEN_KEY = "__TOKEN__";
    public static final String PREFS_TOKENLASTSENT_KEY = "__TOKENLASTSENT__";
    public static final String PREFS_AIINVITATIONGAME_KEY = "__AIGAME__";
    public static final String PREFS_AIINVITATIONDIFFICULTY_KEY = "__AIDIFFICULTY__";
    public static final String PREFS_STAYWITHGAME_KEY = "__STAYWITHGAME__";
    public static final String PREFS_MMAIDIFFICULTY_KEY = "__MMAIDIFFICULTY__";
    public static final String PREFS_MMAICOLOR_KEY = "__MMAICOLOR__";
    public static final String PREFS_MMAIGAME_KEY = "__MMAIGAME__";
    public static final String PREFS_KOTHTIMEOUT_KEY = "__KOTHTIMEOUT__";
    public static final String PREFS_KOTHRESTRICTION_KEY = "__KOTHRESTRICTION__";
    public static final String PREFS_LOADAVATARS_KEY = "__LOADAVATARS__";
    public static final String PREFS_REGISTRATIONSUCCESSFUL_KEY = "__REGISTRATIONSUCCESSFUL__";
    public static final String PREFS_NOTREGISTERED_SHOWN_KEY = "__NOTREGISTEREDSHOWN__";
    public static final String PREFS_DBGAME_KEY = "__DBGAME__";
    // Set once the stored __DBGAME__ spinner index has been shifted for the two
    // Swap2 entries inserted after O-Pente (every Speed game moved by +2).
    public static final String PREFS_DBGAME_SWAP2SHIFT_KEY = "__DBGAME_SWAP2SHIFT__";
    public static final String PREFS_DBAIDIFFICULTY_KEY = "__DBAIDIFFICULTY__";
    public static final String PREFS_DBAIOPENINGBOOK_KEY = "__DBAIOPENINGBOOK__";
    public static final String PREFS_SOCIALGAME_KEY = "__SOCIALGAME__";
    public static final String PREFS_TBONLY_KEY = "__SHOWTBONLY__";
    public static final String PREFS_DBP1RATING_KEY = "__DBP1RATING__";
    public static final String PREFS_DBP2RATING_KEY = "__DBP2RATING__";
    public static final String PREFS_DBPEITHERORBOTH_KEY = "__DBPEITHERORBOTH__";
    public static final String PREFS_DBEXCLUDETIMEOUTS_KEY = "__DBEXCLUDETIMEOUTS__";
    public static final String PREFS_INAPPSOUNDSOFF_KEY = "__INAPPSOUNDSOFF__";
    public static final String PREFS_NOBEGINNERACCEPTREMIND_KEY = "__NOBEGINNERACCEPTREMIND__";
    public static final String PREFS_NAMEEFFECTSANYWAY_KEY = "__NAMEEFFECTSANYWAY__";
    public static final String PREFS_DBLIVEORTB_KEY = "__DBLIVEORTB__";
    public static final String PREFS_DBHEAT_KEY = "__DBHEAT__";
    public static final String PREFS_DOUBLEPASSREMINDER_KEY = "__DOUBLEPASSREMINDER__";
    public static final String PREFS_INSTALLDATE_KEY = "__INSTALLDATE__";
    public static final String PREFS_LASTRATED_KEY = "__LASTRATED__";
    public static final String PREFS_GDPR_KEY = "__GDPR_0__";
    public static final String PREFS_PERSONALIZEDADS_KEY = "__PERSONALIZEDADS__";
    public static final String PREFS_NOTIF_ASK_PENDING_KEY = "__NOTIFASKPENDING__";
    public static final String PREFS_NOTIF_PREPROMPT_SHOWN_KEY = "__NOTIFPREPROMPTSHOWN__";
    public static final String PREFS_NOTIF_BANNER_DISMISSED_KEY = "__NOTIFBANNERDISMISSED__";

    private static SharedPreferences defaultPrefs(Context context) {
        // Same file name and mode PreferenceManager.getDefaultSharedPreferences() uses; that API is deprecated.
        return context.getSharedPreferences(context.getPackageName() + "_preferences", Context.MODE_PRIVATE);
    }

    public static void saveToPrefs(Context context, String key, String value) {
        SharedPreferences prefs = defaultPrefs(context);
        final SharedPreferences.Editor editor = prefs.edit();
        editor.putString(key, value);
        editor.apply();
    }

    public static String getFromPrefs(Context context, String key, String defaultValue) {
        SharedPreferences sharedPrefs = defaultPrefs(context);
        try {
            return sharedPrefs.getString(key, defaultValue);
        } catch (Exception e) {
            e.printStackTrace();
            return defaultValue;
        }
    }

    public static void saveBooleanToPrefs(Context context, String key, boolean value) {
        SharedPreferences prefs = defaultPrefs(context);
        final SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(key, value);
        editor.apply();
    }

    public static boolean getBooleanFromPrefs(Context context, String key, boolean defaultValue) {
        SharedPreferences sharedPrefs = defaultPrefs(context);
        try {
            return sharedPrefs.getBoolean(key, defaultValue);
        } catch (Exception e) {
            e.printStackTrace();
            return defaultValue;
        }
    }

    public static void saveIntToPrefs(Context context, String key, int value) {
        SharedPreferences prefs = defaultPrefs(context);
        final SharedPreferences.Editor editor = prefs.edit();
        editor.putInt(key, value);
        editor.apply();
    }

    public static int getIntFromPrefs(Context context, String key, int defaultValue) {
        SharedPreferences sharedPrefs = defaultPrefs(context);
        try {
            return sharedPrefs.getInt(key, defaultValue);
        } catch (Exception e) {
            e.printStackTrace();
            return defaultValue;
        }
    }

    public static void saveLongToPrefs(Context context, String key, long value) {
        SharedPreferences prefs = defaultPrefs(context);
        final SharedPreferences.Editor editor = prefs.edit();
        editor.putLong(key, value);
        editor.apply();
    }

    public static long getLongFromPrefs(Context context, String key, long defaultValue) {
        SharedPreferences sharedPrefs = defaultPrefs(context);
        try {
            return sharedPrefs.getLong(key, defaultValue);
        } catch (Exception e) {
            e.printStackTrace();
            return defaultValue;
        }
    }

    public static void savePlayerToPrefs(Context context, String value) {
        SharedPreferences prefs = defaultPrefs(context);
        Set<String> players = prefs.getStringSet(PREFS_AUTOCOMPLETEPLAYERS_KEY, null);
        if (players == null) {
            players = new HashSet<String>();
        }
        // getStringSet returns the preferences' own instance, which must not be modified: work on a copy.
        players = new HashSet<String>(players);
        if (!players.contains(value)) {
            players.add(value);
            final SharedPreferences.Editor editor = prefs.edit();
            editor.putStringSet(PREFS_AUTOCOMPLETEPLAYERS_KEY, players);
            editor.apply();
        }
    }

    public static Set<String> getPlayers(Context context) {
        SharedPreferences sharedPrefs = defaultPrefs(context);
        try {
            return sharedPrefs.getStringSet(PREFS_AUTOCOMPLETEPLAYERS_KEY, new HashSet<String>());
        } catch (Exception e) {
            e.printStackTrace();
            return new HashSet<String>();
        }
    }

}