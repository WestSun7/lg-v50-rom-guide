package org.joan.ims;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A call we place, from the first 18x to the BYE, against a scripted peer
 * in this process. Follows the shape of the KT calls of 2026-12-31; every
 * address and number is made up and nothing leaves the host.
 */
public final class TestJoanEarlyDialog {
    static int failures;
    static final String RR = "Record-Route: <sip:a.invalid;lr>, <sip:b.invalid;lr>\r\n"
            + "Record-Route: <sip:c.invalid;lr>\r\n";
    static final String BACK = "<sip:c.invalid;lr>, <sip:b.invalid;lr>, <sip:a.invalid;lr>";
    static final String THERE = "<sip:a.invalid;lr>, <sip:b.invalid;lr>, <sip:c.invalid;lr>";
    static final String CONTACT = "Contact: <sip:gw@198.51.100.7:5080>\r\n";
    static final String SDP = "v=0\r\no=- 1 1 IN IP4 198.51.100.9\r\ns=-\r\n"
            + "c=IN IP4 198.51.100.9\r\nt=0 0\r\nm=audio 40002 RTP/AVP 98\r\n"
            + "a=rtpmap:98 AMR-WB/16000\r\na=fmtp:98 octet-align=1\r\na=sendrecv\r\n";
    static final String REL = "Require: 100rel\r\nRSeq: 1\r\nP-Early-Media: sendrecv\r\n";

    static void check(String name, boolean ok) {
        if (!ok) failures++;
        System.out.println((ok ? "PASS " : "FAIL ") + name);
    }
    static void set(String n, Object v) throws Exception {
        Field f = JoanSipUa.class.getDeclaredField(n);
        f.setAccessible(true);
        f.set(null, v);
    }
    static void inbound(String rx) {
        try {
            Method m = JoanSipUa.class.getDeclaredMethod("handleInbound", String.class);
            m.setAccessible(true);
            m.invoke(null, rx);
        } catch (Exception e) { throw new RuntimeException(e); }
    }
    static String reply(String req, String status, String extra, String body) {
        String to = JoanSipBuilder.header(req, "To");
        return "SIP/2.0 " + status + "\r\nVia: " + JoanSipBuilder.header(req, "Via")
                + "\r\nFrom: " + JoanSipBuilder.header(req, "From") + "\r\nTo: " + to
                + (to.contains("tag=") ? "" : ";tag=far") + "\r\nCall-ID: "
                + JoanSipBuilder.header(req, "Call-ID") + "\r\nCSeq: "
                + JoanSipBuilder.header(req, "CSeq") + "\r\n" + extra
                + "Content-Length: " + body.length() + "\r\n\r\n" + body;
    }

    /** The peer: answers each request we send as {@link #on} decides. */
    abstract static class Peer extends DatagramSocket {
        final List<String> sent = new CopyOnWriteArrayList<>();
        String invite;
        Peer() throws Exception { super((SocketAddress) null); }
        @Override public void send(DatagramPacket p) throws IOException {
            String s = new String(p.getData(), p.getOffset(), p.getLength(),
                    StandardCharsets.US_ASCII);
            sent.add(s);
            if (s.startsWith("INVITE ")) invite = s;
            on(s.substring(0, s.indexOf(' ')), s);
        }
        abstract void on(String method, String req);
        List<String> all(String method) {
            List<String> r = new ArrayList<>();
            for (String s : sent) if (s.startsWith(method + " ")) r.add(s);
            return r;
        }
    }
    static void start(Peer w) throws Exception {
        set("sReg", true); set("sCall", false); set("sLiveHeld", false);
        set("sId", new JoanSipBuilder.Id("private@example.invalid",
                "sip:joan@example.invalid", "example.invalid", "127.0.0.1", 40010, 40011, ""));
        set("sPublicId", "sip:joan@example.invalid"); set("sDlg", null);
        set("sServiceRoute", "<sip:edge.invalid;lr>"); set("sParked", null);
        set("sPcscf", InetAddress.getLoopbackAddress()); set("sPcscfPortS", 5060);
        set("sSockC", w); set("sSockS", null); set("sApp", null);
    }
    static boolean to(String req, String uri, String route) {
        return req.split(" ")[1].equals(uri) && route.equals(JoanSipBuilder.header(req, "Route"));
    }

    static void answered(boolean sdpIn200) throws Exception {
        String n = sdpIn200 ? "answered: " : "answered, SDP only in 183: ";
        List<String> told = new ArrayList<>();
        Peer w = new Peer() {
            @Override void on(String m, String req) {
                if (m.equals("INVITE")) {
                    inbound(reply(req, "100 Trying", "", ""));
                    inbound(reply(req, "180 Ringing", RR + CONTACT, ""));
                    String r183 = reply(req, "183 Session Progress", RR + CONTACT + REL, SDP);
                    inbound(r183);
                    inbound(r183);
                } else if (m.equals("PRACK")) {
                    inbound(reply(req, "200 OK", "", ""));
                    if (all("PRACK").size() == 1) return;
                    String far = JoanSipBuilder.header(req, "To");
                    inbound("UPDATE sip:joan@127.0.0.1 SIP/2.0\r\nVia: SIP/2.0/UDP x;branch=z9hG4bKu\r\nFrom: "
                            + far + "\r\nTo: " + JoanSipBuilder.header(req, "From")
                            + "\r\nCall-ID: " + JoanSipBuilder.header(req, "Call-ID")
                            + "\r\nCSeq: 7 UPDATE\r\nContent-Length: " + SDP.length() + "\r\n\r\n"
                            + SDP.replace("40002", "40004"));
                    inbound(reply(invite, "200 OK", RR + CONTACT, sdpIn200 ? SDP : ""));
                } else if (m.equals("BYE") && all("BYE").size() == 2) {
                    inbound(reply(req, "200 OK", "", ""));
                }
            }
        };
        start(w);
        String r = JoanSipUa.invite("tel:0100000000", false, false, (ringing, media, codec) ->
                told.add(ringing + "/" + (media == null ? "-" : media.port + codec.name)));
        check(n + "OK", "OK".equals(r));
        List<String> pr = w.all("PRACK");
        check(n + "repeated 183 repeats the same PRACK", pr.size() == 2 && pr.get(0).equals(pr.get(1)));
        check(n + "PRACK goes to the Contact over the reversed route",
                to(pr.get(0), "sip:gw@198.51.100.7:5080", BACK));
        check(n + "RAck names the INVITE", "1 1 INVITE".equals(JoanSipBuilder.header(pr.get(0), "RAck")));
        check(n + "180 then early media reported", told.size() >= 2 && told.get(0).equals("true/-")
                && told.get(1).equals("true/40002AMR-WB"));
        check(n + "early UPDATE answered 200", w.sent.stream().anyMatch(s ->
                s.startsWith("SIP/2.0 200") && s.contains("CSeq: 7 UPDATE")));
        String ack = w.all("ACK").get(0);
        check(n + "one ACK, reversed route", w.all("ACK").size() == 1
                && to(ack, "sip:gw@198.51.100.7:5080", BACK) && ack.contains("CSeq: 1 ACK"));
        check(n + "media address", JoanSipUa.mediaIp() != null
                && JoanSipUa.mediaPort() == (sdpIn200 ? 40002 : 40004)
                && Boolean.TRUE.equals(JoanSipUa.mediaAmrWideband()));
        JoanSipUa.hangup();
        Thread.sleep(2500);
        List<String> bye = w.all("BYE");
        check(n + "BYE repeated until answered, then not", bye.size() == 2 && bye.get(0).equals(bye.get(1)));
        check(n + "BYE reversed route, next CSeq", to(bye.get(0), "sip:gw@198.51.100.7:5080", BACK)
                && bye.get(0).contains("CSeq: 3 BYE"));
    }

    static Object call(String n, Class<?>[] types, Object... args) throws Exception {
        Method m = JoanSipUa.class.getDeclaredMethod(n, types);
        m.setAccessible(true);
        return m.invoke(null, args);
    }

    /** A peer that answers INVITE, UPDATE and BYE; UPDATE as told. */
    static class CallPeer extends Peer {
        volatile String update = "200 OK";
        final java.util.Queue<String> in = new java.util.concurrent.ConcurrentLinkedQueue<>();
        CallPeer() throws Exception { }
        @Override void on(String m, String req) {
            if (m.equals("INVITE")) inbound(reply(req, "200 OK", RR + CONTACT, SDP));
            else if (m.equals("UPDATE")) inbound(reply(req, update, "", ""));
            else if (m.equals("BYE")) inbound(reply(req, "200 OK", "", ""));
        }
        @Override public void receive(DatagramPacket p) throws IOException {
            String s = in.poll();
            if (s == null) throw new java.net.SocketTimeoutException();
            byte[] b = s.getBytes(StandardCharsets.US_ASCII);
            System.arraycopy(b, 0, p.getData(), 0, b.length);
            p.setLength(b.length);
        }
    }
    static String farBye(String invite) {
        return "BYE sip:joan@127.0.0.1 SIP/2.0\r\nVia: SIP/2.0/UDP x;branch=z9hG4bKb\r\nFrom: "
                + JoanSipBuilder.header(invite, "To") + ";tag=far\r\nTo: "
                + JoanSipBuilder.header(invite, "From") + "\r\nCall-ID: "
                + JoanSipBuilder.header(invite, "Call-ID") + "\r\nCSeq: 9 BYE\r\nContent-Length: 0\r\n\r\n";
    }

    /** The registration is refreshed during a call, as adopt() does it. */
    static void refreshed(boolean samePort) throws Exception {
        String n = "refresh in a call, " + (samePort ? "same port: " : "new port: ");
        CallPeer old = new CallPeer();
        CallPeer oldS = new CallPeer();
        start(old);
        set("sSockS", oldS);
        set("sLocal", InetAddress.getLoopbackAddress());
        check(n + "call up", "OK".equals(JoanSipUa.invite("tel:0100000000")));
        CallPeer now = new CallPeer();
        call("setAsideLocked", new Class<?>[] { boolean.class }, samePort);
        set("sSockC", now);
        int port = samePort ? 40011 : 40021;
        set("sId", new JoanSipBuilder.Id("private@example.invalid",
                "sip:joan@example.invalid", "example.invalid", "127.0.0.1", 40020, port, ""));
        call("refreshTargets", new Class<?>[] { String.class }, "test");
        Thread.sleep(300);
        List<String> up = now.all("UPDATE");
        check(n + "one UPDATE with the current Contact on the dialog", up.size() == 1
                && JoanSipBuilder.header(up.get(0), "Contact").contains("@127.0.0.1:" + port + ">")
                && to(up.get(0), "sip:gw@198.51.100.7:5080", BACK));
        check(n + "old server socket " + (samePort ? "closed" : "open"), oldS.isClosed() == samePort);
        check(n + "call still up", JoanSipUa.callActive());
        (samePort ? old : oldS).in.add(farBye(old.invite));
        call("pollOld", new Class<?>[0]);
        check(n + "BYE on an old socket ends the call", !JoanSipUa.callActive());
        check(n + "and is answered from there", old.sent.stream().anyMatch(s ->
                s.startsWith("SIP/2.0 200") && s.contains("CSeq: 9 BYE")) && now.sent.size() == 1);
        call("closeOldLocked", new Class<?>[0]);
        check(n + "old sockets closed after", old.isClosed() && oldS.isClosed());
    }

    /** The far end ended the call and we missed it: 481 to our UPDATE. */
    static void forgotten() throws Exception {
        CallPeer w = new CallPeer();
        start(w);
        check("missed BYE: call up", "OK".equals(JoanSipUa.invite("tel:0100000000")));
        w.update = "500 Server Error";
        String cid = JoanSipUa.currentCallId();
        call("checkDialog", new Class<?>[] { String.class }, cid);
        check("missed BYE: another refusal does not end it", JoanSipUa.callActive());
        w.update = "481 Call/Transaction Does Not Exist";
        call("checkDialog", new Class<?>[] { String.class }, cid);
        check("missed BYE: 481 ends it, without a BYE", !JoanSipUa.callActive() && w.all("BYE").isEmpty());
    }

    static void declined() throws Exception {
        Peer w = new Peer() {
            @Override void on(String m, String req) {
                if (m.equals("INVITE")) {
                    inbound(reply(req, "180 Ringing", RR + CONTACT, ""));
                    inbound(reply(req, "487 Request Terminated", CONTACT
                            + "Reason: SIP;cause=603;text=\"Decline\"\r\n", ""));
                }
            }
        };
        start(w);
        String r = JoanSipUa.invite("tel:0100000000");
        check("declined: reason kept", "ERR invite 487 cause=603".equals(r));
        check("declined: ACK repeats the INVITE's URI and route",
                to(w.all("ACK").get(0), "tel:0100000000", "<sip:edge.invalid;lr>"));
    }

    static void cancelled() throws Exception {
        Peer w = new Peer() {
            @Override void on(String m, String req) {
                if (m.equals("INVITE")) {
                    inbound(reply(req, "180 Ringing", RR + CONTACT, ""));
                    JoanSipUa.cancelDial();
                } else if (m.equals("CANCEL")) {
                    inbound(reply(req, "200 OK", "", ""));
                    inbound(reply(invite, "487 Request Terminated", "", ""));
                }
            }
        };
        start(w);
        check("hung up while ringing: cancelled", "ERR cancelled".equals(JoanSipUa.invite("tel:0100000000")));
        check("hung up while ringing: one CANCEL, no BYE", w.all("CANCEL").size() == 1 && w.all("BYE").isEmpty());
    }

    static void received() throws Exception {
        Peer w = new Peer() {
            @Override void on(String m, String req) {
                if (m.equals("BYE")) inbound(reply(req, "200 OK", "", ""));
            }
        };
        start(w);
        set("sHeldInvite", "INVITE sip:joan@127.0.0.1 SIP/2.0\r\nVia: SIP/2.0/UDP x;branch=z9hG4bKi\r\n" + RR
                + "From: <sip:far@example.invalid>;tag=far\r\nTo: <sip:joan@example.invalid>\r\nCall-ID: in1\r\n"
                + "CSeq: 5 INVITE\r\n" + CONTACT + "Content-Length: " + SDP.length() + "\r\n\r\n" + SDP);
        check("received: answered", "OK".equals(JoanSipUa.answer()));
        JoanSipUa.hangup();
        check("received: BYE keeps the recorded order",
                to(w.all("BYE").get(0), "sip:gw@198.51.100.7:5080", THERE));
    }

    public static void main(String[] args) throws Exception {
        String quoted = "SIP/2.0 200 OK\r\nRecord-Route: \"x, y\" <sip:a;lr>,<sip:b,c;lr>\r\n\r\n";
        check("route set: commas inside a hop", "<sip:b,c;lr>, \"x, y\" <sip:a;lr>"
                .equals(JoanSipBuilder.routeSet(quoted, true, "")));
        check("route set: none recorded", "none".equals(
                JoanSipBuilder.routeSet("SIP/2.0 200 OK\r\n\r\n", true, "none")));
        check("P-Early-Media", !JoanSipBuilder.earlyMediaDenied(null)
                && !JoanSipBuilder.earlyMediaDenied("supported")
                && !JoanSipBuilder.earlyMediaDenied("sendonly, gated")
                && JoanSipBuilder.earlyMediaDenied("inactive")
                && JoanSipBuilder.earlyMediaDenied("recvonly"));
        java.security.SecureRandom rng = new java.security.SecureRandom();
        JoanSipBuilder.Params p1 = JoanSipBuilder.Params.random(rng);
        JoanSipBuilder.Params p2 = JoanSipBuilder.Params.renewing(rng, p1.portS, p1.portC);
        check("renewed ports: server kept, client and SPIs new", p2.portS == p1.portS
                && p2.portC != p1.portC && p2.spiC != p1.spiC && p2.spiS != p1.spiS);
        answered(true);
        answered(false);
        declined();
        cancelled();
        received();
        refreshed(true);
        refreshed(false);
        forgotten();
        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
