package be.submanifold.pentelive.net;

import androidx.annotation.StringRes;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

import be.submanifold.pentelive.R;

/** Maps a network failure to plain user-facing text. */
public final class NetErrors {

    public enum Kind { OFFLINE, TIMEOUT, SESSION, OTHER }

    private NetErrors() {
    }

    public static Kind kind(Throwable t) {
        if (t == null) {
            return Kind.OTHER;
        }
        Kind k = classify(t);
        if (k == Kind.OTHER && t.getCause() != null) {
            k = classify(t.getCause());
        }
        return k;
    }

    private static Kind classify(Throwable t) {
        if (t instanceof UnknownHostException || t instanceof ConnectException
                || t instanceof NoRouteToHostException) {
            return Kind.OFFLINE;
        }
        if (t instanceof SocketTimeoutException) {
            return Kind.TIMEOUT;
        }
        if (t instanceof LoginRejectedException || t instanceof NotLoggedInException) {
            return Kind.SESSION;
        }
        return Kind.OTHER;
    }

    @StringRes
    public static int messageRes(Kind k) {
        switch (k) {
            case OFFLINE:
                return R.string.err_offline;
            case TIMEOUT:
                return R.string.err_timeout;
            case SESSION:
                return R.string.err_session;
            default:
                return R.string.err_other;
        }
    }

    @StringRes
    public static int messageRes(Throwable t) {
        return messageRes(kind(t));
    }
}
