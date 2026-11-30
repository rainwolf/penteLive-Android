package be.submanifold.pentelive;

import android.os.Parcel;
import android.os.Parcelable;

/**
 * Created by waliedothman on 28/05/16.
 */
public class Tournament implements Parcelable {
    private final String game;
    private final String name;
    private final String tournamentID;
    private final String round;
    private final String tournamentState;
    private final String date;
    private final boolean registered;

    public static final String DOT = "\u2B24";
    public static final String CHECK = "\u2713";

    public Tournament(String game, String name, String tournamentID, String round, String tournamentState, String date, boolean registered) {
        this.game = game;
        this.name = name;
        this.tournamentID = tournamentID;
        this.round = round;
        this.tournamentState = tournamentState;
        this.date = date;
        this.registered = registered;
    }

    public boolean isRegistered() {
        return registered;
    }

    public String statusGlyph() {
        return registered ? CHECK : DOT;
    }

    public String getDate() {
        return date;
    }

    public String getTournamentState() {
        return tournamentState;
    }

    public String getRound() {
        return round;
    }

    public String getTournamentID() {
        return tournamentID;
    }

    public String getName() {
        return name;
    }

    public String getGame() {
        return game;
    }

    protected Tournament(Parcel in) {
        game = in.readString();
        name = in.readString();
        tournamentID = in.readString();
        round = in.readString();
        tournamentState = in.readString();
        date = in.readString();
        registered = in.readByte() != 0;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(game);
        dest.writeString(name);
        dest.writeString(tournamentID);
        dest.writeString(round);
        dest.writeString(tournamentState);
        dest.writeString(date);
        dest.writeByte((byte) (registered ? 1 : 0));
    }

    @SuppressWarnings("unused")
    public static final Parcelable.Creator<Tournament> CREATOR = new Parcelable.Creator<Tournament>() {
        @Override
        public Tournament createFromParcel(Parcel in) {
            return new Tournament(in);
        }

        @Override
        public Tournament[] newArray(int size) {
            return new Tournament[size];
        }
    };
}