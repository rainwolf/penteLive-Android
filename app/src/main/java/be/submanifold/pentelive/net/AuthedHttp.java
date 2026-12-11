package be.submanifold.pentelive.net;

import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import be.submanifold.pentelive.MyApplication;
import be.submanifold.pentelive.PentePlayer;
import be.submanifold.pentelive.RedactingLog;

/**
 * Authenticated HttpURLConnection requests that carry no credentials in the URL.
 *
 * <p>Authentication rides on the shared cookie store ({@link SharedCookies}): the session
 * cookie, and the name2/password2 cookies from which the server's LoginFilter re-creates an
 * expired session by itself. The password leaves the device only in the body of the login
 * POST.
 *
 * <p>Each request first makes sure the store holds the login cookies, and logs in if not.
 * If the server still answers "not logged in" ({@link LoggedOutDetector}), it logs in once
 * more (single-flight across threads) and retries the request once. Failures are logged and
 * thrown as IOExceptions, so call sites keep their existing IOException handling:
 * {@link LoginRejectedException} when the stored credentials no longer log in, and
 * {@link NotLoggedInException} when the retry is still logged out.
 */
public final class AuthedHttp {

    private static final String TAG = "AuthedHttp";
    /** Read timeout of the plain get/post paths. */
    public static final int DEFAULT_TIMEOUT_MS = 30_000;
    /** Connect timeout ceiling: the connect timeout is min(this, the request timeout). */
    public static final int CONNECT_TIMEOUT_MS = 15_000;
    static final int LOGIN_TIMEOUT_MS = 30_000;
    private static final String LOGIN_PATH = "/gameServer/login.jsp";

    /** The final response of one exchange. */
    public static final class Reply {
        /** Status code of the final response. */
        public final int code;
        /** URL path of the final response; GETs follow redirects, POSTs do not. */
        public final String finalPath;
        /** The whole body, decoded as UTF-8. */
        public final String body;

        Reply(int code, String finalPath, String body) {
            this.code = code;
            this.finalPath = finalPath;
            this.body = body;
        }
    }

    /** Builds a form body; evaluated again for the retry after a re-login. */
    public interface FormSupplier {
        String form() throws IOException;
    }

    private interface Exchange {
        Reply run() throws IOException;
    }

    private static AuthedHttp shared;

    public static synchronized AuthedHttp shared() {
        if (shared == null) {
            shared = new AuthedHttp(new StaticBaseUrlProvider(PentePlayer.development),
                    new SharedPrefsSession(MyApplication.getContext()), SharedCookies.storage());
        }
        return shared;
    }

    private final BaseUrlProvider urls;
    private final Session session;
    private final CookieStorage cookies;
    private final Object lock = new Object();
    /** Bumped under {@link #lock} after every successful login; read without it. */
    private volatile int generation = 0;
    private final int defaultTimeoutMs;

    AuthedHttp(BaseUrlProvider urls, Session session, CookieStorage cookies) {
        this(urls, session, cookies, DEFAULT_TIMEOUT_MS);
    }

    AuthedHttp(BaseUrlProvider urls, Session session, CookieStorage cookies, int defaultTimeoutMs) {
        this.urls = urls;
        this.session = session;
        this.cookies = cookies;
        this.defaultTimeoutMs = defaultTimeoutMs;
    }

    /** GET {@code pathAndQuery} (e.g. "/gameServer/mobile/json/game.jsp?gid=1"), following redirects. */
    public Reply get(String pathAndQuery) throws IOException {
        return send(pathAndQuery, () -> exchangeGet(pathAndQuery, false, defaultTimeoutMs));
    }

    /**
     * As {@link #get(String)}, but a 4xx/5xx response is returned (code and error body) instead
     * of thrown, for endpoints whose JSON error text the UI shows.
     */
    public Reply getAllowingErrors(String pathAndQuery) throws IOException {
        return send(pathAndQuery, () -> exchangeGet(pathAndQuery, true, defaultTimeoutMs));
    }

    /** As {@link #getAllowingErrors(String)}, with a read timeout of {@code timeoutMs} (0 = none) and a connect timeout of at most 15 s. */
    public Reply getAllowingErrors(String pathAndQuery, int timeoutMs) throws IOException {
        return send(pathAndQuery, () -> exchangeGet(pathAndQuery, true, timeoutMs));
    }

    /**
     * POST a JSON body to {@code path} with a 30 s connect and read timeout; a 4xx/5xx response is returned
     * (code and error body) instead of thrown.
     */
    public Reply postJsonAllowingErrors(String path, String json) throws IOException {
        return send(path, () -> exchangePost(path, json, JSON_TIMEOUT_MS, true, JSON_TYPE));
    }

    /** POST the form body {@code form} to {@code path}, without following a redirect. */
    public Reply postForm(String path, String form) throws IOException {
        return send(path, () -> exchangePost(path, form, defaultTimeoutMs, false, FORM_TYPE));
    }

    /** As {@link #postForm(String, String)}, with a body that is built again for the retry. */
    public Reply postForm(String path, FormSupplier form) throws IOException {
        return send(path, () -> exchangePost(path, form.form(), defaultTimeoutMs, false, FORM_TYPE));
    }

    /**
     * As {@link #postForm(String, String)}, but a 4xx/5xx response is returned (code and error
     * body) instead of thrown. This is the app-auth path of /gameServer/kids: the server
     * rejects a cookie-only POST without a same-host Origin/Referer with 403, so the stored
     * credentials go along as the name2/password2 form parameters, rebuilt for every attempt
     * so the retry after a re-login carries them too.
     */
    public Reply postFormAllowingErrors(String path, String form) throws IOException {
        return send(path, () -> exchangePost(path,
                form + "&" + Forms.encode("name2", session.name(), "password2", session.password()),
                defaultTimeoutMs, true, FORM_TYPE));
    }

    /**
     * As {@link #postFormAllowingErrors(String, String)}, but appends no credentials: the cookie
     * session authenticates, as for /gameServer/tb/game. A 4xx/5xx response is returned (code and
     * body) instead of thrown, so a JSON error body such as a 409 conflict reaches the caller.
     */
    public Reply postFormReturningErrors(String path, String form, int timeoutMs) throws IOException {
        return send(path, () -> exchangePost(path, form, timeoutMs, true, FORM_TYPE));
    }

    /**
     * The value of the server-set password2 cookie (the server-encrypted password), logging
     * in first if the store has no login cookies. mobile/json/index.jsp takes it as its
     * password parameter, so the plaintext does not have to be sent again.
     */
    public String passwordToken() throws IOException {
        ensureLoginCookies();
        String token = storedLoginCookies().get("password2");
        if (token == null) {
            throw new IllegalStateException("password2 cookie missing after the login check");
        }
        return token;
    }

    /**
     * The explicit login from LoginActivity. Clears the whole cookie store first: the server
     * ignores posted credentials while the request carries a valid session, so a leftover
     * session would let a wrong password, or another user, appear to log in.
     */
    public LoginResponse.Outcome loginFresh(String name, String password) throws IOException {
        synchronized (lock) {
            cookies.removeAll();
            Map<String, String> left = storedLoginCookies();
            if (left.containsKey("JSESSIONID") || left.containsKey("name2") || left.containsKey("password2")) {
                throw new IllegalStateException("cookie store still holds login cookies after removeAll");
            }
            LoginResponse.Outcome outcome = login(name, password);
            if (outcome == LoginResponse.Outcome.SUCCESS) {
                generation++;
            }
            cookies.flush();
            return outcome;
        }
    }

    private Reply send(String pathAndQuery, Exchange exchange) throws IOException {
        ensureLoginCookies();
        int seenGeneration = generation;
        String requestPath = new URL(urls.baseUrl() + pathAndQuery).getPath();
        Reply first = exchange.run();
        if (!LoggedOutDetector.isLoggedOut(requestPath, first.finalPath, first.body)) {
            return first;
        }
        relogin(seenGeneration);
        Reply retry = exchange.run();
        if (LoggedOutDetector.isLoggedOut(requestPath, retry.finalPath, retry.body)) {
            NotLoggedInException e = new NotLoggedInException("still logged out after re-login: " + requestPath);
            RedactingLog.e(TAG, "request failed", e);
            throw e;
        }
        return retry;
    }

    private void ensureLoginCookies() throws IOException {
        int seenGeneration = generation;
        Map<String, String> stored = storedLoginCookies();
        if (!stored.containsKey("name2") || !stored.containsKey("password2")) {
            relogin(seenGeneration);
        }
    }

    /**
     * Logs in with the stored credentials, unless another thread already did since
     * {@code seenGeneration}. Unlike {@link #loginFresh}, it keeps the store, except for the
     * session cookie: while the request carries a live session, LoginFilter ignores the posted
     * credentials and sets no name2/password2 cookies.
     */
    private void relogin(int seenGeneration) throws IOException {
        synchronized (lock) {
            if (generation != seenGeneration) {
                return;
            }
            // Tomcat sets JSESSIONID host-only at the ROOT context path "/"; the same name, host
            // and path make CookieManager replace it, and Max-Age=0 then drops it.
            cookies.setCookie(urls.baseUrl() + "/", "JSESSIONID=; Max-Age=0; Path=/");
            LoginResponse.Outcome outcome = login(session.name(), session.password());
            if (outcome != LoginResponse.Outcome.SUCCESS) {
                LoginRejectedException e = new LoginRejectedException("re-login with the stored credentials: " + outcome);
                RedactingLog.e(TAG, "re-login failed", e);
                throw e;
            }
            generation++;
            cookies.flush();
            Log.i(TAG, "re-logged in");
        }
    }

    /** POSTs the credentials to login.jsp; on success, checks that the login cookies were stored for {@code name}. */
    private LoginResponse.Outcome login(String name, String password) throws IOException {
        Reply reply = exchangePost(LOGIN_PATH,
                Forms.encode("mobile", "", "name2", name, "password2", password), LOGIN_TIMEOUT_MS, false, FORM_TYPE);
        LoginResponse.Outcome outcome = LoginResponse.classify(reply.body);
        if (outcome == LoginResponse.Outcome.SUCCESS) {
            Map<String, String> stored = storedLoginCookies();
            // LoginFilter stores the trimmed, lower-cased name.
            if (!name.trim().equalsIgnoreCase(stored.get("name2")) || !stored.containsKey("password2")) {
                throw new IllegalStateException("login succeeded but its name2/password2 cookies were not stored");
            }
        }
        return outcome;
    }

    private Map<String, String> storedLoginCookies() {
        return CookieHeader.parse(cookies.cookieHeader(urls.baseUrl() + "/gameServer/"));
    }

    private static final String FORM_TYPE = "application/x-www-form-urlencoded; charset=UTF-8";
    private static final String JSON_TYPE = "application/json; charset=UTF-8";
    private static final int JSON_TIMEOUT_MS = 30_000;

    private Reply exchangeGet(String pathAndQuery, boolean allowErrors, int timeoutMs) throws IOException {
        HttpURLConnection connection = open(pathAndQuery, timeoutMs);
        return allowErrors ? readAllowingErrors(connection) : read(connection);
    }

    /**
     * @param timeoutMs read timeout, and the connect timeout capped at {@link #CONNECT_TIMEOUT_MS};
     *     0 keeps HttpURLConnection's default (none), though no public path passes 0 any more
     * @param allowErrors return a 4xx/5xx response instead of throwing
     */
    private Reply exchangePost(String path, String form, int timeoutMs, boolean allowErrors,
            String contentType) throws IOException {
        HttpURLConnection connection = open(path, timeoutMs);
        byte[] body = form.getBytes(StandardCharsets.UTF_8);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setRequestProperty("Content-Type", contentType);
        connection.setFixedLengthStreamingMode(body.length);
        try (OutputStream out = connection.getOutputStream()) {
            out.write(body);
        }
        return allowErrors ? readAllowingErrors(connection) : read(connection);
    }

    private HttpURLConnection open(String pathAndQuery, int timeoutMs) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(urls.baseUrl() + pathAndQuery).openConnection();
        connection.setConnectTimeout(timeoutMs == 0 ? 0 : Math.min(CONNECT_TIMEOUT_MS, timeoutMs));
        connection.setReadTimeout(timeoutMs);
        return connection;
    }

    /** getInputStream throws for 4xx/5xx, as the call sites' own reads did. */
    private static Reply read(HttpURLConnection connection) throws IOException {
        return readFrom(connection, connection.getInputStream());
    }

    /** Reads the error stream of a 4xx/5xx response (none: empty body) instead of throwing. */
    private static Reply readAllowingErrors(HttpURLConnection connection) throws IOException {
        InputStream in = connection.getResponseCode() >= 400
                ? connection.getErrorStream() : connection.getInputStream();
        return readFrom(connection, in);
    }

    private static Reply readFrom(HttpURLConnection connection, InputStream stream) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (stream != null) {
            try (InputStream in = stream) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    bytes.write(buffer, 0, n);
                }
            }
        }
        return new Reply(connection.getResponseCode(), connection.getURL().getPath(),
                new String(bytes.toByteArray(), StandardCharsets.UTF_8));
    }
}
