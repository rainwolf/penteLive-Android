package be.submanifold.pentelive.net;

/** Outcome of a mobile-servlet call: accepted, rejected with the server's own words, or no answer. */
public final class ServerReply {

    public enum Kind { OK, REJECTED, NETWORK }

    public final Kind kind;
    /** The server's error sentence for a REJECTED reply; null when it gave none. */
    public final String serverText;
    /** The failure for a NETWORK reply. */
    public final Throwable error;

    private ServerReply(Kind kind, String serverText, Throwable error) {
        this.kind = kind;
        this.serverText = serverText;
        this.error = error;
    }

    public static ServerReply ok() {
        return new ServerReply(Kind.OK, null, null);
    }

    public static ServerReply rejected(String serverText) {
        return new ServerReply(Kind.REJECTED, serverText, null);
    }

    public static ServerReply network(Throwable e) {
        return new ServerReply(Kind.NETWORK, null, e);
    }

    public boolean isOk() {
        return kind == Kind.OK;
    }

    private static final String[] PREFIXES = {"Creating set failed: ", "Reply Invitation failed: ", "Error: "};

    /** The server's error sentence in an HTML or text body, or null if there is none. */
    public static String extractError(String body) {
        if (body == null) {
            return null;
        }
        for (String prefix : PREFIXES) {
            int at = body.indexOf(prefix);
            if (at < 0) {
                continue;
            }
            int start = at + prefix.length();
            int end = start;
            while (end < body.length() && body.charAt(end) != '<' && body.charAt(end) != '\n') {
                end++;
            }
            String text = unescape(body.substring(start, end).trim());
            return text.isEmpty() ? null : text;
        }
        return null;
    }

    private static String unescape(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&amp;", "&");
    }

    /** Classifies a reply of a mobile servlet: a 4xx/5xx or an error sentence rejects, else OK. */
    public static ServerReply fromMobileReply(int code, String body) {
        if (code >= 400) {
            return rejected(extractError(body));
        }
        String text = extractError(body);
        return text != null ? rejected(text) : ok();
    }
}
