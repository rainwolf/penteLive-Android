package be.submanifold.pentelive.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class NetErrorsTest {
    @Test public void offline() { assertEquals(NetErrors.Kind.OFFLINE, NetErrors.kind(new java.net.UnknownHostException("x")));
        assertEquals(NetErrors.Kind.OFFLINE, NetErrors.kind(new java.net.ConnectException("x"))); }
    @Test public void timeout() { assertEquals(NetErrors.Kind.TIMEOUT, NetErrors.kind(new java.net.SocketTimeoutException())); }
    @Test public void session() { assertEquals(NetErrors.Kind.SESSION, NetErrors.kind(new LoginRejectedException("x")));
        assertEquals(NetErrors.Kind.SESSION, NetErrors.kind(new NotLoggedInException("x"))); }
    @Test public void other() { assertEquals(NetErrors.Kind.OTHER, NetErrors.kind(new java.io.IOException("x"))); assertEquals(NetErrors.Kind.OTHER, NetErrors.kind(null)); }
    @Test public void wrappedCauseIsWalkedOnce() {
        assertEquals(NetErrors.Kind.TIMEOUT, NetErrors.kind(new java.io.IOException("w", new java.net.SocketTimeoutException())));
    }
    @Test public void messagesDistinct() { assertNotEquals(NetErrors.messageRes(NetErrors.Kind.OFFLINE), NetErrors.messageRes(NetErrors.Kind.TIMEOUT)); }
}
