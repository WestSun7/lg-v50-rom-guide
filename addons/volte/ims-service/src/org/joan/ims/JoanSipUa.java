package org.joan.ims; // Modified 2026-12 for the LG V50 on LineageOS 24; see V50-CHANGES.md.

import android.content.Context;
import android.net.IpSecManager;
import android.net.IpSecTransform;
import android.net.Network;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;

import java.io.FileDescriptor;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

/**
 * In-app SIP UA: keeps the IPsec sockets after REGISTER 200 so INVITE and
 * inbound requests can use them. Never logs identities or request-URIs.
 */
final class JoanSipUa {
    static final int RTP_PORT = 40000;

    /** Refresh at 80% of the granted lifetime, within these bounds. */
    private static final long REFRESH_FLOOR_MS = 60_000L;
    private static final long REFRESH_CAP_MS = 30 * 60_000L;

    private static final Object LOCK = new Object();
    private static volatile boolean sReg;
    private static volatile boolean sCall;
    private static Context sApp;
    private static Network sNet;
    private static InetAddress sLocal;
    private static InetAddress sPcscf;
    private static DatagramSocket sSockC;
    private static DatagramSocket sSockS;
    private static Socket sTcpClient;
    private static final StringBuilder sTcpClientAcc = new StringBuilder();
    private static IpSecManager sIpsec;
    private static AutoCloseable[] sHeld;
    private static IpSecTransform sOutC, sInC, sOutS, sInS;
    private static FileDescriptor sTcpS, sTcpC, sTcpPeer;
    private static final StringBuilder sTcpAcc = new StringBuilder();
    private static volatile boolean sReplyTcp;
    private static volatile long sRegisteredAtMs;
    private static volatile int sExpiresSec;
    private static JoanSipBuilder.Id sId;
    private static String sPani;
    private static String sSecVerify;
    private static String sServiceRoute;
    private static String sPublicId;
    private static int sPcscfPortS;
    private static Thread sListen;

    private static volatile JoanSipBuilder.Dialog sDlg;
    private static volatile String sDest;
    private static volatile String sTarget;
    private static volatile String sRoute;
    private static volatile String sToHdr;
    private static volatile String sFromHdr;
    private static volatile String sHeldInvite;
    /** Exact 200 OK for the INVITE that established the live dialog. */
    private static volatile String sInvite200;
    private static volatile String sOurToTag;
    private static volatile String sRingingToTag;
    private static volatile InetAddress sMediaIp;
    private static volatile int sMediaPort;
    private static volatile int sMediaRtcpPort;
    /** Negotiated payload type, and TRUE/FALSE for AMR-WB/NB, null=PCMU. */
    private static volatile int sMediaPt;
    /** Encoder bitrate from the negotiated AMR mode-set; 0 = codec default. */
    private static volatile int sMediaAmrBitrate;
    /** Framing the peer negotiated; false means bandwidth-efficient. */
    private static volatile boolean sMediaAmrOct;
    /** Highest mode the negotiated mode-set allows; -1 when unrestricted. */
    private static volatile int sMediaAmrMaxMode = -1;
    /**
     * Payload type both ends agreed for RFC 4733 telephone-event, or 0.
     *
     * <p>Zero is not a valid dynamic payload type, so it doubles as "the
     * peer did not offer one" -- in which case there is no way to send a
     * digit this call and sendDtmf must say so rather than put tones into
     * a speech codec that will mangle them.
     */
    private static volatile int sMediaTePt;
    private static volatile Boolean sMediaAmrWb;
    private static volatile boolean sMediaMux;
    /** True when the live dialog is on hold (sendonly, no RTP). */
    private static volatile boolean sLiveHeld;
    /** Second established dialog, parked (held) while another is live. */
    private static volatile Leg sParked;
    /**
     * Every outbound INVITE is routed by both Call-ID and INVITE CSeq. A
     * parked leg can legitimately retransmit a 2xx while another leg has a
     * newer re-INVITE in flight, so a single global "last 2xx" queue is not
     * a safe transaction boundary. Multiple INVITE transactions can also be
     * legitimately in flight at once (optimistic swap hold + parked-leg
     * resume), so the waiters live in a map keyed by Call-ID#CSeq.
     */
    private static final java.util.concurrent.ConcurrentHashMap<String,
            InviteWait> sInviteWaits = new java.util.concurrent.ConcurrentHashMap<>();
    private static final JoanSipBuilder.InviteAckArchive sInviteAcks =
            new JoanSipBuilder.InviteAckArchive();
    /** Initial-INVITE wait, overridable offline (bench keeps 30 s). */
    static volatile long sInviteTimeoutMs = 30_000L;
    /** Once the far end is ringing: KT's own no-answer limit, the longest. */
    private static final long RING_TIMEOUT_MS = 180_000L;

    /** What an unanswered call of ours hears from the network. */
    interface DialProgress {
        /**
         * @param ringing the far end has said 180
         * @param media where early audio comes from, or null when the
         *        network offers none or has said there is none
         * @param codec the codec of that audio
         */
        void onProgress(boolean ringing, JoanSipBuilder.Media media,
                        JoanSipBuilder.Codec codec);
    }

    /** One early dialog: an INVITE of ours between its first 18x and final. */
    private static final class Early {
        final JoanSipBuilder.Dialog dlg;
        final int inviteCseq;
        final DialProgress progress;
        /* Everything below belongs to the remote tag named here; another
         * tag is another branch of a forked call and starts over. */
        String tag = "";
        int rseq;
        byte[] prack;
        boolean ringing;
        boolean denied;
        volatile JoanSipBuilder.Media media;
        volatile JoanSipBuilder.Codec codec;
        /** The network's UPDATE replaced the media; the INVITE loop acts. */
        volatile boolean updated;

        Early(JoanSipBuilder.Dialog dlg, int inviteCseq,
              DialProgress progress) {
            this.dlg = dlg;
            this.inviteCseq = inviteCseq;
            this.progress = progress;
        }

        void tell() {
            if (progress != null && !sCancelWanted) {
                progress.onProgress(ringing, denied ? null : media, codec);
            }
        }
    }

    /** The call being set up, for requests the network sends inside it. */
    private static volatile Early sEarly;

    /**
     * One 18x on a call we are placing: acknowledge it if it is reliable
     * and pass on what it says about ringing and early audio.
     */
    private static void onProvisional(Early e, JoanSipBuilder.Id id,
                                      String dest, String serviceRoute,
                                      int status, String rx) {
        String tag = JoanSipBuilder.extractToTag(rx);
        if (!tag.equals(e.tag)) {
            e.tag = tag;
            e.rseq = 0;
            e.prack = null;
            e.media = null;
            e.codec = null;
            e.denied = false;
        }
        int rseq = headerRseq(rx);
        if (rseq > 0) {
            if (rseq < e.rseq) {
                return;
            }
            boolean repeat = rseq == e.rseq;
            if (!repeat) {
                /* The early dialog's own target and route set, RFC 3262 s4
                 * and RFC 3261 s12.1.2. The INVITE's belong to the INVITE. */
                String c = JoanSipBuilder.header(rx, "Contact");
                e.rseq = rseq;
                e.prack = JoanSipBuilder.buildPrack(id, e.dlg,
                        c == null ? dest : JoanSipBuilder.contactUri(c),
                        JoanSipBuilder.routeSet(rx, true, serviceRoute),
                        sSecVerify, JoanSipBuilder.header(rx, "To"),
                        JoanSipBuilder.header(rx, "From"), rseq,
                        e.inviteCseq).getBytes(StandardCharsets.US_ASCII);
            }
            try {
                /* A repeated 18x means our PRACK was lost: the same
                 * request again, never a new one. */
                send(sSockC, sPcscf, sPcscfPortS, e.prack);
                JoanTrace.note("app PRACK sent rseq=" + rseq
                        + (repeat ? " again" : ""));
            } catch (Exception ex) {
                JoanTrace.note("app PRACK send fail");
            }
            if (repeat) {
                return;
            }
        }
        if (status == 180) {
            e.ringing = true;
        }
        String pem = JoanSipBuilder.header(rx, "P-Early-Media");
        if (pem != null) {
            e.denied = JoanSipBuilder.earlyMediaDenied(pem);
        }
        JoanSipBuilder.Media m = JoanSipBuilder.parseSdp(rx);
        if (m != null) {
            e.media = m;
            e.codec = m.codec(m.payloadType);
        }
        JoanTrace.note("app early " + status + " sdp="
                + (m == null ? "no" : m.codecName + "/" + m.payloadType)
                + " pem=" + (pem == null ? "none" : pem));
        e.tell();
    }
    /** Waits for non-INVITE finals (REFER/SUBSCRIBE), keyed cid#cseq. */
    private static final java.util.concurrent.ConcurrentHashMap<String,
            InviteWait> sReferWaits = new java.util.concurrent.ConcurrentHashMap<>();

    /** One owner per dialog, not one global slot (RFC 3261 14.1). */
    private static final class InviteFlight {
        final boolean held;
        final java.util.concurrent.CompletableFuture<String> result =
                new java.util.concurrent.CompletableFuture<>();
        InviteFlight(boolean held) { this.held = held; }
    }
    private static final java.util.concurrent.ConcurrentHashMap<String,
            InviteFlight> sInviteFlights = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean inFlightOn(String callId) {
        return callId != null && sInviteFlights.containsKey(callId);
    }

    private static String pollReply(InviteWait wait, long timeoutMs) {
        try {
            return wait.replies.poll(Math.max(1, timeoutMs),
                    java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private static class Leg {
        JoanSipBuilder.Dialog dlg;
        String dest, target, route, toHdr, fromHdr, ourToTag;
        InetAddress mediaIp;
        int mediaPort, mediaRtcpPort, mediaPt;
        /* A parked leg carried only the payload type, so resuming one
         * restored AMR at the codec default bitrate, octet-aligned even
         * when the call had negotiated bandwidth-efficient, and with no
         * mode-set ceiling. Snapshot every negotiated parameter. */
        int mediaAmrBitrate, mediaAmrMaxMode, mediaTePt;
        boolean mediaAmrOct;
        Boolean mediaAmrWb;
        boolean mux;
        boolean held;
    }

    private static final class InviteWait {
        final String callId;
        final int cseq;
        final java.util.concurrent.LinkedBlockingQueue<String> replies =
                new java.util.concurrent.LinkedBlockingQueue<>();

        InviteWait(String callId, int cseq) {
            this.callId = callId;
            this.cseq = cseq;
        }

        String key() {
            return callId + "#" + cseq;
        }

        boolean matches(String otherCallId, int otherCseq) {
            return callId != null && callId.equals(otherCallId)
                    && cseq == otherCseq;
        }
    }

    private static void registerInviteWait(InviteWait w) {
        sInviteWaits.put(w.key(), w);
    }

    private static void clearInviteWait(InviteWait w) {
        sInviteWaits.remove(w.key(), w);
    }

    static boolean swapInProgress() {
        return sParked != null;
    }

    private JoanSipUa() {}

    static boolean isRegistered() {
        return sReg;
    }

    static boolean callActive() {
        return sCall;
    }

    /** True when the live dialog is already held (sendonly). answer() uses
     * this to avoid a second hold re-INVITE when the framework already
     * held the call during switchWaitingOrHoldingAndActive. */
    /* ------------------------------------------------------------------
     * Session timers, RFC 4028. The policy is in JoanSessionTimer; this
     * is the state it drives and the one thread that watches the clock.
     *
     * Without this a dialog has no keepalive: if the far end disappears
     * without a BYE -- core restarted, proxy dropped the dialog, radio
     * gone for good -- nothing says so, and the call stays on screen with
     * no session behind it and no way to place another.
     * ------------------------------------------------------------------ */

    /** Interval both ends settled on, in seconds; 0 = untimed session. */
    private static volatile int sSeAgreedSec;
    /** Which side owes the refreshes. */
    private static volatile int sSeRefresher = JoanSessionTimer.REFRESHER_UNKNOWN;
    /** True when this side sent the INVITE. */
    private static volatile boolean sSeWeAreUac;
    /** The peer's Allow, so a refresh uses a method it accepts. */
    private static volatile String sSePeerAllow;
    /** Epoch ms at which to send our refresh; 0 = nothing scheduled. */
    private static volatile long sSeRefreshAt;
    /** Epoch ms at which the session is over if nothing refreshed it. */
    private static volatile long sSeExpiresAt;
    private static volatile Thread sSeThread;
    /** Call-ID the armed timer belongs to, so a stale tick cannot fire. */
    private static volatile String sSeCallId;

    static int sessionExpiresAgreed() {
        return sSeAgreedSec;
    }

    /**
     * Arm the timers from a message that carried the negotiated interval.
     *
     * @param msg       the 2xx we received (UAC) or the INVITE we answered
     *                  (UAS)
     * @param weAreUac  true when we sent the INVITE
     * @param peerAllow the peer's Allow header, or null
     */
    private static void sessionTimerArm(String msg, boolean weAreUac,
                                        String peerAllow, String callId) {
        int sec = JoanSessionTimer.parseExpires(
                JoanSipBuilder.header(msg, "Session-Expires"));
        if (sec <= 0) {
            /* The peer did not agree to a timed session. Refreshing one it
             * never agreed to is worse than not having the safety net. */
            sessionTimerStop("peer did not time the session");
            return;
        }
        int refresher = JoanSessionTimer.parseRefresher(
                JoanSipBuilder.header(msg, "Session-Expires"));
        if (refresher == JoanSessionTimer.REFRESHER_UNKNOWN) {
            refresher = weAreUac ? JoanSessionTimer.REFRESHER_UAC
                    : JoanSessionTimer.REFRESHER_UAS;
        }
        sSeAgreedSec = sec;
        sSeRefresher = refresher;
        sSeWeAreUac = weAreUac;
        sSePeerAllow = peerAllow;
        sSeCallId = callId;
        sessionTimerRearm("negotiated");
        sessionTimerStartThread();
    }

    /** Push both deadlines out; called whenever a refresh succeeds. */
    private static void sessionTimerRearm(String why) {
        int sec = sSeAgreedSec;
        if (sec <= 0) {
            return;
        }
        boolean we = JoanSessionTimer.weRefresh(sSeRefresher, sSeWeAreUac);
        long now = System.currentTimeMillis();
        sSeRefreshAt = now + JoanSessionTimer.refreshDueMs(sec, we);
        sSeExpiresAt = now + JoanSessionTimer.expiryDueMs(sec);
        JoanTrace.note("session timer " + why + " interval=" + sec
                + "s refresher=" + (we ? "us" : "peer")
                + " refresh_in=" + (JoanSessionTimer.refreshDueMs(sec, we) / 1000)
                + "s");
    }

    private static void sessionTimerStop(String why) {
        if (sSeAgreedSec != 0 || sSeRefreshAt != 0) {
            JoanTrace.note("session timer off: " + why);
        }
        sSeAgreedSec = 0;
        sSeRefresher = JoanSessionTimer.REFRESHER_UNKNOWN;
        sSeRefreshAt = 0;
        sSeExpiresAt = 0;
        sSeCallId = null;
        sSePeerAllow = null;
    }

    private static void sessionTimerStartThread() {
        Thread t = sSeThread;
        if (t != null && t.isAlive()) {
            return;
        }
        t = new Thread(JoanSipUa::sessionTimerLoop, "joan-sip-setimer");
        t.setDaemon(true);
        sSeThread = t;
        t.start();
    }

    /**
     * One second of granularity is plenty for intervals measured in
     * minutes, and polling keeps the deadline logic in one place rather
     * than spread over every path that could reschedule it.
     */
    private static void sessionTimerLoop() {
        while (sReg) {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                return;
            }
            int sec = sSeAgreedSec;
            String cid = sSeCallId;
            if (sec <= 0 || cid == null) {
                continue;
            }
            if (!sCall || !dialogAlive(cid)) {
                sessionTimerStop("call ended");
                continue;
            }
            long now = System.currentTimeMillis();
            if (JoanSessionTimer.due(sSeExpiresAt, now)) {
                /* RFC 4028 s7: the session is over. Not a timeout to retry
                 * through -- there is nothing on the other end to retry
                 * at. Ending the call is what makes the failure visible
                 * instead of leaving a dead call on screen. */
                JoanTrace.note("session timer expired after " + sec
                        + "s with no refresh; ending call");
                sessionTimerStop("expired");
                /* Off-thread: hangup() sends a BYE and takes LOCK, and
                 * this loop must stay free to notice the next tick.
                 * JoanCallSession's watcher sees the call go inactive and
                 * tells the framework, the same path a remote BYE takes. */
                final String dead = cid;
                new Thread(() -> hangup(dead), "joan-sip-se-bye").start();
                continue;
            }
            if (JoanSessionTimer.due(sSeRefreshAt, now)) {
                /* Clear the deadline first: the refresh can take seconds,
                 * and a second tick meanwhile would send it twice. */
                sSeRefreshAt = 0;
                sessionTimerRefresh(cid);
            }
        }
    }

    /**
     * Refresh the session with an in-dialog UPDATE.
     *
     * @return "OK" on a 2xx, or an error string. A 422 is surfaced with
     *         its Min-SE so the caller can raise the interval rather than
     *         retrying the value the peer just refused.
     */
    private static String sendSessionUpdate(String callId) {
        synchronized (UPDATE_LOCK) {
            return sendUpdate(callId);
        }
    }

    /** One UPDATE at a time; never taken while holding LOCK. */
    private static final Object UPDATE_LOCK = new Object();

    private static String sendUpdate(String callId) {
        JoanSipBuilder.Id id;
        JoanSipBuilder.Dialog dlg;
        String target, route, toHdr, fromHdr;
        int cseq;
        synchronized (LOCK) {
            if (sId == null) {
                return "ERR no dialog";
            }
            Leg p = sParked;
            if (callId != null && p != null && p.dlg != null
                    && callId.equals(p.dlg.callId)) {
                dlg = p.dlg;
                target = p.target != null && !p.target.isEmpty()
                        ? p.target : p.dest;
                route = p.route;
                toHdr = p.toHdr;
                fromHdr = p.fromHdr;
            } else {
                if (sDlg == null || !sCall) {
                    return "ERR no dialog";
                }
                if (callId != null && sDlg.callId != null
                        && !callId.equals(sDlg.callId)) {
                    return "ERR leg not found";
                }
                dlg = sDlg;
                target = sTarget != null && !sTarget.isEmpty()
                        ? sTarget : sDest;
                route = sRoute;
                toHdr = sToHdr;
                fromHdr = sFromHdr;
            }
            id = idSnapshot();
            cseq = ++dlg.cseq;
        }
        /* The interval belongs to the timed call, which a parked one or an
         * untimed one is not. */
        final boolean timed = dlg.callId != null
                && dlg.callId.equals(sSeCallId);
        if (target == null || target.isEmpty()) {
            return "ERR no target";
        }
        String extra = (timed ? JoanSipBuilder.sessionTimerRefreshHeaders(
                sSeAgreedSec, sSeRefresher) : "")
                + "Allow: " + JoanSipBuilder.ALLOW + "\r\n";
        String msg = JoanSipBuilder.buildUpdate(id, dlg, target, route,
                sSecVerify, toHdr, fromHdr, cseq, extra);
        if (msg == null) {
            return "ERR update build";
        }
        NonInviteWait w = new NonInviteWait(dlg.callId, cseq, "UPDATE",
                dlg.branch, null, JoanSipBuilder.tagOf(fromHdr),
                JoanSipBuilder.tagOf(toHdr));
        sNonInviteWaits.put(w.callId + "#UPDATE#" + w.cseq, w);
        final byte[] pkt = msg.getBytes(StandardCharsets.US_ASCII);
        try {
            sendReply(pkt);
        } catch (Exception e) {
            sNonInviteWaits.remove(w.callId + "#UPDATE#" + w.cseq, w);
            return "ERR update send";
        }
        try {
            String rx = awaitResending(w, pkt, "UPDATE");
            if (rx == null) {
                return "ERR update timeout";
            }
            JoanSipBuilder.Reply p = JoanSipBuilder.parseReply(rx);
            if (p == null) {
                return "ERR update reply";
            }
            if (p.status >= 200 && p.status < 300) {
                /* The peer may lower the interval in its answer; take the
                 * value it actually agreed to, not the one we asked for. */
                int agreed = JoanSessionTimer.parseExpires(
                        JoanSipBuilder.header(rx, "Session-Expires"));
                if (timed && agreed > 0 && agreed != sSeAgreedSec) {
                    JoanTrace.note("session timer peer lowered interval "
                            + sSeAgreedSec + "s -> " + agreed + "s");
                    sSeAgreedSec = agreed;
                }
                return "OK";
            }
            if (p.status == 422) {
                int peerMin = JoanSessionTimer.parseMinSe(
                        JoanSipBuilder.header(rx, "Min-SE"));
                int retry = JoanSessionTimer.retryExpiresAfter422(
                        peerMin, SE_MAX_SEC);
                JoanTrace.note("session timer 422 min_se=" + peerMin
                        + " retry=" + retry);
                if (timed && retry > 0) {
                    sSeAgreedSec = retry;
                    return "ERR update 422 retry";
                }
                return "ERR update 422";
            }
            return "ERR update " + p.status;
        } finally {
            sNonInviteWaits.remove(w.callId + "#UPDATE#" + w.cseq, w);
        }
    }

    /** Longest session interval we will agree to hold. */
    private static final int SE_MAX_SEC = 7200;

    /**
     * Handle a refresh the peer sent us, and produce the Session-Expires
     * to echo in our 200.
     *
     * <p>Only the expiry deadline moves. The refresher does not change on
     * a refresh: RFC 4028 keeps the role from the initial negotiation, and
     * treating every inbound refresh as a handover would have both sides
     * stop refreshing the moment they disagreed about whose turn it was.
     */
    private static String sessionTimerOnInboundRefresh(String req,
                                                       String what) {
        int sec = JoanSessionTimer.parseExpires(
                JoanSipBuilder.header(req, "Session-Expires"));
        if (sec <= 0) {
            /* Not a session refresh, just an in-dialog request. */
            return "";
        }
        int tooSmall = JoanSessionTimer.rejectBelowMinSe(
                sec, JoanSipBuilder.sessionMinSeSec());
        if (tooSmall > 0) {
            /* Answering 200 to an interval below our Min-SE would commit
             * us to a session we said we would not hold. The peer is told
             * the value we accept, in a header it already understands. */
            JoanTrace.note("session timer inbound " + what + " interval "
                    + sec + "s below min_se " + tooSmall + "s");
            return "Min-SE: " + tooSmall + "\r\n";
        }
        if (sec > SE_MAX_SEC) {
            sec = SE_MAX_SEC;
        }
        int refresher = sSeRefresher != JoanSessionTimer.REFRESHER_UNKNOWN
                ? sSeRefresher
                : JoanSessionTimer.parseRefresher(
                        JoanSipBuilder.header(req, "Session-Expires"));
        sSeAgreedSec = sec;
        sSeRefresher = refresher;
        if (sSeCallId == null) {
            sSeCallId = JoanSipBuilder.header(req, "Call-ID");
        }
        sessionTimerRearm("refreshed by peer " + what);
        sessionTimerStartThread();
        return JoanSipBuilder.sessionTimerAnswerHeaders(sec, refresher);
    }

    /**
     * Whether a re-INVITE leaves the media we already negotiated intact.
     *
     * <p>A refresh normally re-offers the same thing, and answering 200 to
     * one that does is safe. An offer that no longer carries the payload
     * type this call is running is a real media change, and pretending to
     * accept it would leave both ends sending codecs the other cannot
     * decode -- a call that stays up and goes silent, which is worse than
     * an honest 488.
     */
    private static boolean reInviteKeepsNegotiatedMedia(String rx) {
        JoanSipBuilder.Media o = JoanSipBuilder.parseSdp(rx);
        if (o == null) {
            return true; // no offer at all: nothing to disagree about
        }
        int pt = sMediaPt;
        for (JoanSipBuilder.Codec c : o.codecs) {
            if (c.pt == pt) {
                return true;
            }
        }
        JoanTrace.note("app inbound re-INVITE drops negotiated pt=" + pt
                + "; not treating it as a session refresh");
        return false;
    }

    /**
     * The peer held or resumed us. Answer 200 with the mirrored
     * direction, move the media, and tell the framework so the UI says
     * "on hold" rather than showing a connected call with no audio.
     */
    private static void handlePeerDirectionChange(String rx,
                                                  JoanSipBuilder.Media offer) {
        boolean held = JoanSipBuilder.isHeldByPeer(offer.direction);
        String ours = JoanSipBuilder.mirrorDirection(offer.direction);
        JoanTrace.note("app inbound re-INVITE peer " + (held ? "hold" : "resume")
                + " their=" + offer.direction + " ours=" + ours);
        String sdp = JoanSipBuilder.sdpAnswer(sId.localIp, RTP_PORT, offer,
                JoanSipBuilder.selectAnswerCodec(offer));
        String seOut = sessionTimerOnInboundRefresh(rx, "re-INVITE");
        try {
            sendReply(buildResponse(rx, 200, "OK", sId, sOurToTag, sdp,
                    seOut.isEmpty() ? null : seOut)
                    .getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            JoanTrace.note("app peer hold answer send fail");
            return;
        }
        sLiveHeld = held;
        if (held) {
            /* Keep the socket and the dialog; only the audio stops. The
             * peer is still entitled to send us media in the sendonly
             * case, but there is nothing to play it into while the
             * framework shows the call held. */
            JoanMedia.stop();
        } else if (sMediaIp != null) {
            startMediaForActiveCall();
        }
        JoanMmTelFeature.onPeerHoldChanged(
                JoanSipBuilder.header(rx, "Call-ID"), held);
    }

    /** Restart RTP on the currently negotiated parameters. */
    private static boolean startMediaForActiveCall() {
        return JoanMedia.startRtp(sApp, sNet, sLocal, sMediaIp, sMediaPort,
                sMediaRtcpPort, sMediaMux, sMediaPt, sMediaAmrWb,
                sMediaAmrBitrate, sMediaAmrOct, sMediaAmrMaxMode, sMediaTePt);
    }

    /**
     * Drop all call state after an SRVCC, without signalling.
     *
     * <p>The dialogs are gone because the network moved them, not because
     * they ended: a BYE here would reach a core that has already handed
     * the call to CS. The registration stays -- SRVCC moves the calls,
     * not the binding.
     */
    static void forgetCallsAfterSrvcc() {
        synchronized (LOCK) {
            sessionTimerStop("srvcc");
            sCall = false;
            sLiveHeld = false;
            sParked = null;
            sDlg = null;
            sHeldInvite = null;
        }
        JoanMedia.stop();
    }

    /** Whether the reg-event subscription is already in place. */
    private static volatile boolean sRegEventSubscribed;

    /**
     * Subscribe to our own registration event package, once per binding.
     *
     * <p>Off-thread and best-effort. A core that does not offer the
     * package answers 489 Bad Event or 404, and that is not a reason to
     * fail a registration that otherwise worked -- the refresh timer
     * remains the backstop it has always been. Failing loudly here would
     * turn a missing optional feature into a handset that will not
     * register.
     */
    private static void subscribeRegEvent() {
        if (sRegEventSubscribed || sPublicId == null || sPublicId.isEmpty()) {
            return;
        }
        sRegEventSubscribed = true;
        new Thread(() -> {
            try {
                JoanSipBuilder.Id id = idSnapshot();
                JoanSipBuilder.Dialog dlg = new JoanSipBuilder.Dialog();
                dlg.cseq = 0;
                String msg = JoanSipBuilder.buildRegEventSubscribe(id, dlg,
                        JoanSipBuilder.aorOf(sPublicId), sServiceRoute,
                        sSecVerify, sExpiresSec > 0 ? sExpiresSec : 600000);
                if (msg == null) {
                    return;
                }
                NonInviteWait w = new NonInviteWait(dlg.callId, dlg.cseq,
                        "SUBSCRIBE", JoanSipBuilder.branchOf(msg), null,
                        dlg.fromTag, "");
                sNonInviteWaits.put(w.callId + "#SUBSCRIBE#" + w.cseq, w);
                try {
                    sendReply(msg.getBytes(StandardCharsets.US_ASCII));
                    String rx = waitNonInviteFinal(w, 10000);
                    JoanSipBuilder.Reply p = rx == null ? null
                            : JoanSipBuilder.parseReply(rx);
                    JoanTrace.note("reg-event subscribe "
                            + (p == null ? "no reply" : String.valueOf(p.status)));
                } finally {
                    sNonInviteWaits.remove(w.callId + "#SUBSCRIBE#" + w.cseq, w);
                }
            } catch (Throwable t) {
                JoanTrace.note("reg-event subscribe "
                        + t.getClass().getSimpleName());
            }
        }, "joan-sip-regevent").start();
    }

    /**
     * Our +sip.instance value, which the REGISTER Contact carries.
     *
     * <p>Globally unique to this handset, so it is a far better
     * discriminator than the host if the network echoes it back -- and
     * unlike "accept any contact", it cannot let another endpoint on the
     * same public identity deregister this one. The value is derived from
     * the IMEI and must never be logged; only whether it matched.
     */
    private static String ourInstanceId() {
        JoanSipBuilder.Id id = sId;
        if (id == null || id.imei == null || id.imei.isEmpty()) {
            return null;
        }
        return JoanSipBuilder.imeiInstance(id.imei);
    }

    /** Our own contact URI, for matching ourselves in a reginfo body. */
    private static String ourContactUri() {
        JoanSipBuilder.Id id = sId;
        if (id == null || id.localIp == null) {
            return null;
        }
        return "sip:joan@" + JoanSipBuilder.bracket(id.localIp)
                + ":" + id.contactPort;
    }

    /**
     * A reg-event NOTIFY told us something about our own binding.
     *
     * <p>A terminated binding is acted on immediately rather than waiting
     * for the refresh to fail: between the network dropping us and the
     * next REGISTER the handset shows itself registered and takes no
     * calls, which is the failure this subscription exists to shorten.
     */
    private static void handleRegEventNotify(String rx) {
        String body = JoanSipBuilder.bodyOf(rx);
        int state = JoanRegInfo.parse(body, ourContactUri(), ourInstanceId());
        if (state == JoanRegInfo.STATE_UNKNOWN
                || state == JoanRegInfo.STATE_ACTIVE) {
            /* "unknown" on its own is a second mystery rather than a
             * diagnosis: it cannot say whether the body carried no
             * contacts, or carried somebody else's. The structural
             * description carries no identity -- counts and attribute
             * values only. */
            JoanTrace.note("reg-event notify state="
                    + (state == JoanRegInfo.STATE_ACTIVE ? "active" : "unknown")
                    + " " + JoanRegInfo.describe(body, ourContactUri(),
                            ourInstanceId()));
            return;
        }
        boolean retry = state == JoanRegInfo.STATE_TERMINATED_REREGISTER;
        JoanTrace.note("reg-event notify: binding terminated"
                + (retry ? "; re-registering" : "; network refused us"));
        if (sCall) {
            /* Same restraint as an IMS bearer loss during a call: the
             * dialog is still up and releasing the UA would take it with
             * us. The call ending re-runs this. */
            JoanTrace.note("reg-event: call active; deferring release");
            return;
        }
        release();
        if (retry) {
            JoanDriver.poke(JoanAppRegister.JoanRegLifecycle
                    .POKE_IMS_AVAILABLE);
        }
    }

    private static void sessionTimerRefresh(String callId) {
        boolean useUpdate = JoanSessionTimer.refreshWithUpdate(
                JoanSipBuilder.sessionRefreshMethod(), sSePeerAllow);
        JoanTrace.note("session timer refresh via "
                + (useUpdate ? "UPDATE" : "re-INVITE")
                + " cid=" + callId);
        String r = useUpdate ? sendSessionUpdate(callId)
                : reInviteLive(liveHeld(), callId);
        if ("ERR update 422 retry".equals(r)) {
            /* sSeAgreedSec was raised to the peer's Min-SE; one immediate
             * retry at the value it demanded, then treat it as a failure
             * rather than looping against a peer that keeps refusing. */
            r = sendSessionUpdate(callId);
        }
        if (r != null && r.startsWith("OK")) {
            sessionTimerRearm("refreshed");
            return;
        }
        JoanTrace.note("session timer refresh failed: " + r);
        if (r != null && (r.equals("ERR update 481")
                || r.equals("ERR reinvite 481"))) {
            endDeadDialog(callId);
            return;
        }
        if (useUpdate) {
            /* A peer that advertised UPDATE and then refused it still has
             * to be refreshed somehow; fall back once rather than letting
             * the session run out on a method argument. */
            String r2 = reInviteLive(liveHeld(), callId);
            if (r2 != null && r2.startsWith("OK")) {
                sessionTimerRearm("refreshed by re-INVITE fallback");
                return;
            }
            JoanTrace.note("session timer re-INVITE fallback failed: " + r2);
        }
        /* Leave sSeExpiresAt alone. If the peer is simply slow, an inbound
         * refresh still rearms us; if it is gone, expiry ends the call. */
    }

    static boolean liveHeld() {
        return sCall && sLiveHeld;
    }

    static String currentCallId() {
        JoanSipBuilder.Dialog d = sDlg;
        return d != null ? d.callId : null;
    }

    static boolean dialogAlive(String sipCallId) {
        if (sipCallId == null || sipCallId.isEmpty()) {
            return false;
        }
        synchronized (LOCK) {
            if (sDlg != null && sipCallId.equals(sDlg.callId)) {
                return sCall;
            }
            if (sParked != null && sParked.dlg != null
                    && sipCallId.equals(sParked.dlg.callId)) {
                return true;
            }
            if (sHeldInvite != null && sipCallId.equals(
                    JoanSipBuilder.header(sHeldInvite, "Call-ID"))) {
                return true;
            }
        }
        return false;
    }

    static boolean callHeld(String sipCallId) {
        if (sipCallId == null) {
            return false;
        }
        synchronized (LOCK) {
            if (sDlg != null && sipCallId.equals(sDlg.callId)) {
                return sLiveHeld;
            }
            if (sParked != null && sParked.dlg != null
                    && sipCallId.equals(sParked.dlg.callId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Milliseconds until this registration must be refreshed, 0 when it is
     * due now or there is nothing registered.
     *
     * The registrar is free to grant less than the Expires we asked for,
     * and when its grant lapses the binding is gone while this side still
     * believes it is registered: MO calls fail and MT calls never arrive.
     * The cap re-validates the binding periodically even when the grant is
     * long, which is what the driver's old "re-register in 30m" comment
     * intended before the app path stopped re-registering at all.
     */
    static long msUntilRefresh() {
        if (!sReg) {
            return 0;
        }
        long lead = JoanSipBuilder.refreshLeadMs(sExpiresSec,
                REFRESH_CAP_MS, REFRESH_FLOOR_MS);
        long left = sRegisteredAtMs + lead - System.currentTimeMillis();
        return left > 0 ? left : 0;
    }

    /** Tear the binding down so the driver's backoff path takes over. */
    static void release() {
        synchronized (LOCK) {
            releaseLocked();
        }
        JoanRegistration.setRegistered(false, null);
        JoanTrace.note("app UA released");
    }

    static InetAddress mediaIp() {
        return sMediaIp;
    }

    static int mediaPort() {
        return sMediaPort;
    }

    static int mediaPt() {
        return sMediaPt;
    }

    static int mediaAmrBitrate() {
        return sMediaAmrBitrate;
    }

    static boolean mediaAmrOctetAligned() {
        return sMediaAmrOct;
    }

    static int mediaAmrMaxMode() {
        return sMediaAmrMaxMode;
    }

    static int mediaTePt() {
        return sMediaTePt;
    }

    static Boolean mediaAmrWideband() {
        return sMediaAmrWb;
    }

    /** The peer's RTCP port from its a=rtcp:, or the RTP port + 1. */
    static int mediaRtcpPort() {
        return sMediaRtcpPort > 0 ? sMediaRtcpPort : sMediaPort + 1;
    }

    static boolean mediaMux() {
        return sMediaMux;
    }

    static Network network() {
        return sNet;
    }

    static InetAddress localAddr() {
        return sLocal;
    }

    static String register(Context ctx) {
        return JoanAppRegister.run(ctx);
    }

    static void adopt(Context ctx, Network net, InetAddress local,
                      InetAddress pcscf, int pcscfPortS,
                      JoanSipBuilder.Id id, String pani, String secVerify,
                      String reg2Msg,
                      DatagramSocket sockC, DatagramSocket sockS,
                      Socket tcpClient,
                      IpSecManager ipsec, AutoCloseable[] held) {
        boolean liveCalls = inCall();
        InetAddress wasLocal = sLocal;
        String wasCallId = currentCallId();
        synchronized (LOCK) {
            if (liveCalls) {
                /* A successful refresh re-plumbs sockets and SAs, but the
                 * dialogs survive RFC 3261 12: tearing them down here would
                 * hang up a live call every ~29 minutes. Keep call state;
                 * release transport/security for replacement below. */
                JoanTrace.note("app adopt: refresh with live call(s); "
                        + "dialogs preserved");
            }
            if (liveCalls && sSockC != null && local.equals(sLocal)) {
                setAsideLocked(sId != null
                        && sId.contactPort == id.contactPort);
            } else {
                releaseLocked(!liveCalls);
            }
            sApp = ctx.getApplicationContext();
            sNet = net;
            sLocal = local;
            sPcscf = pcscf;
            sPcscfPortS = pcscfPortS;
            sId = id;
            sPani = pani;
            sSecVerify = secVerify;
            sServiceRoute = JoanSipBuilder.header(reg2Msg, "Service-Route");
            /* Fails closed on a USIM-only card: see
             * JoanSipBuilder.dialIdentity. */
            sPublicId = JoanSipBuilder.dialIdentity(
                    JoanSipBuilder.header(reg2Msg, "P-Associated-URI"),
                    id.impu, id.impi);
            sSockC = sockC;
            sSockS = sockS;
            sTcpClient = tcpClient;
            sTcpClientAcc.setLength(0);
            sIpsec = ipsec;
            sHeld = held;
            if (held != null && held.length >= 4) {
                sOutC = held[0] instanceof IpSecTransform ? (IpSecTransform) held[0] : null;
                sInC = held[1] instanceof IpSecTransform ? (IpSecTransform) held[1] : null;
                sOutS = held[2] instanceof IpSecTransform ? (IpSecTransform) held[2] : null;
                sInS = held[3] instanceof IpSecTransform ? (IpSecTransform) held[3] : null;
            }
            sReg = sPublicId != null && !sPublicId.isEmpty();
            if (!liveCalls) {
                sCall = false;
            }
            sReplyTcp = false;
            sExpiresSec = JoanSipBuilder.grantedExpiresSeconds(
                    reg2Msg, id.contactPort);
            sRegisteredAtMs = System.currentTimeMillis();
        }
        if (sReg) {
            /* Same as native hold_protected_ports: TCP listen on port-s
             * and port-c. P-CSCF delivers inbound INVITE over TCP. */
            sTcpS = tcpListen(id.contactPort, sInS, sOutS);
            sTcpC = tcpListen(id.viaPort, sInC, sOutC);
            JoanRegistration.setRegistered(true, null);
            startListen();
            JoanTrace.note("app UA registered public=yes tcp_s="
                    + (sTcpS != null) + " tcp_c=" + (sTcpC != null)
                    + " granted=" + sExpiresSec + "s refresh_in="
                    + (msUntilRefresh() / 1000) + "s");
            subscribeRegEvent();
        } else {
            JoanTrace.note("app UA REGISTER 200 but no public identity");
        }
        if (sReg && liveCalls && wasLocal != null
                && !wasLocal.equals(local)) {
            /* The registration was re-plumbed onto a different local
             * address while a call was up -- a VoWiFi/VoLTE swap, or a
             * PDN that came back with a new address. The dialog survived
             * (RFC 3261 s12), but everything bound to the old address did
             * not: the RTP socket cannot send from an address the
             * interface no longer has, and the peer is still sending to
             * it. Left alone this is a call that stays on screen, stays
             * silent, and never ends. */
            migrateCallToNewAddress(wasLocal, local, wasCallId);
        } else if (sReg && liveCalls) {
            refreshTargets("registration refreshed");
        }
    }

    /** The binding a new registration from this address would replace. */
    static JoanSipBuilder.Id liveBindingOn(InetAddress local) {
        synchronized (LOCK) {
            return sReg && sId != null && local != null
                    && local.equals(sLocal) ? sId : null;
        }
    }

    /** A call is up, parked, ringing here, or being placed. */
    private static boolean inCall() {
        return sCall || sParked != null || sHeldInvite != null || sDialing;
    }

    /**
     * The transport of a registration that has been refreshed, kept while
     * a call set up over it is alive.
     *
     * <p>A refresh takes a new client port and new security associations.
     * Answers to what was sent before it, an INVITE still ringing above
     * all, may come to the old ones (TS 33.203 s7.4.1a keeps them for
     * pending transactions). Where the server port had to change too, the
     * peer's own requests come to the old port until it has our new
     * Contact: on KT (450-08, 2026-12-31) a BYE found it closed, and the
     * call stayed up here after the other side had hung up.
     */
    private static final class OldTransport {
        DatagramSocket sockC, sockS;
        Socket tcpClient;
        FileDescriptor tcpS, tcpC, tcpPeer;
        IpSecTransform inC, outC, inS, outS;
        AutoCloseable[] held;
        InetAddress pcscf;
        int pcscfPortS;
        final StringBuilder peerAcc = new StringBuilder();
        final StringBuilder clientAcc = new StringBuilder();
        /** Which way the message now being handled came in. */
        boolean fromPeer, fromClient;

        /** One message that arrived here, or null. */
        String poll() {
            byte[] buf = new byte[4096];
            fromPeer = fromClient = false;
            for (DatagramSocket s : new DatagramSocket[] { sockS, sockC }) {
                String rx = s == null ? null
                        : JoanAppRegister.tryRecv(s, buf, 5);
                if (rx != null) {
                    JoanSipCapture.call("received", rx);
                    return rx;
                }
            }
            if (tcpClient != null && !tcpClient.isClosed()) {
                String rx = JoanSipBuilder.extractOne(clientAcc);
                try {
                    InputStream is = tcpClient.getInputStream();
                    if (rx == null && is.available() > 0) {
                        int n = is.read(buf);
                        if (n > 0) {
                            clientAcc.append(new String(buf, 0, n,
                                    StandardCharsets.ISO_8859_1));
                        }
                        rx = JoanSipBuilder.extractOne(clientAcc);
                    }
                } catch (Exception ignored) {
                    // a dead connection has nothing to say
                }
                if (rx != null) {
                    fromClient = true;
                    return rx;
                }
            }
            FileDescriptor got = acceptOne(tcpS, inS, outS);
            if (got == null) {
                got = acceptOne(tcpC, inC, outC);
            }
            if (got != null) {
                closeFd(tcpPeer);
                tcpPeer = got;
                peerAcc.setLength(0);
            }
            String rx = JoanSipBuilder.extractOne(peerAcc);
            if (rx == null && tcpPeer != null) {
                try {
                    StructPollfd p = new StructPollfd();
                    p.fd = tcpPeer;
                    p.events = (short) OsConstants.POLLIN;
                    if (Os.poll(new StructPollfd[] { p }, 5) > 0) {
                        int n = Os.read(tcpPeer, buf, 0, buf.length);
                        if (n <= 0) {
                            throw new java.io.IOException("closed");
                        }
                        peerAcc.append(new String(buf, 0, n,
                                StandardCharsets.ISO_8859_1));
                        rx = JoanSipBuilder.extractOne(peerAcc);
                    }
                } catch (Exception e) {
                    closeFd(tcpPeer);
                    tcpPeer = null;
                }
            }
            fromPeer = rx != null;
            return rx;
        }

        /** Answer the way the request came. */
        void reply(byte[] pkt) throws Exception {
            if (fromPeer && tcpPeer != null) {
                int off = 0;
                while (off < pkt.length) {
                    int n = Os.write(tcpPeer, pkt, off, pkt.length - off);
                    if (n <= 0) {
                        throw new java.io.IOException("tcp write");
                    }
                    off += n;
                }
            } else if (fromClient && tcpClient != null) {
                tcpClient.getOutputStream().write(pkt);
                tcpClient.getOutputStream().flush();
            } else {
                sockC.send(new DatagramPacket(pkt, pkt.length, pcscf,
                        pcscfPortS));
            }
            JoanSipCapture.call("sent",
                    new String(pkt, StandardCharsets.US_ASCII));
        }

        void close(IpSecManager ipsec) {
            closeFd(tcpPeer);
            closeFd(tcpS);
            closeFd(tcpC);
            tcpPeer = tcpS = tcpC = null;
            if (tcpClient != null) {
                try { tcpClient.close(); } catch (Exception ignored) { }
            }
            for (DatagramSocket s : new DatagramSocket[] { sockC, sockS }) {
                if (s == null) {
                    continue;
                }
                if (ipsec != null) {
                    try {
                        ipsec.removeTransportModeTransforms(s);
                    } catch (Exception ignored) {
                        // closing it is what matters
                    }
                }
                s.close();
            }
            if (held != null) {
                for (AutoCloseable c : held) {
                    if (c != null) {
                        try { c.close(); } catch (Exception ignored) { }
                    }
                }
            }
        }
    }

    /** Newest last. */
    private static final java.util.concurrent.CopyOnWriteArrayList<
            OldTransport> sOld =
            new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Enough for a peer that never takes the new Contact; IpSecService
     * allows one app 64 SPIs, and each of these holds eight. */
    private static final int MAX_OLD = 3;
    /** After the last call: the far end may still repeat its BYE. */
    private static final long OLD_LINGER_MS = 32_000L;
    private static volatile long sOldIdleAtMs;
    /** Set on the listen thread while it handles a message from there. */
    private static final ThreadLocal<OldTransport> sRxOld =
            new ThreadLocal<>();

    /**
     * Put the current transport aside instead of closing it. Dialogs and
     * outstanding transactions stay: their answers come to these ports.
     *
     * @param sameServerPort the new sockets are on this server port as
     *        well; the old ones must not compete for what arrives there
     */
    private static void setAsideLocked(boolean sameServerPort) {
        OldTransport o = new OldTransport();
        o.sockC = sSockC;
        o.sockS = sSockS;
        o.tcpClient = sTcpClient;
        o.clientAcc.append(sTcpClientAcc);
        o.tcpS = sTcpS;
        o.tcpC = sTcpC;
        o.tcpPeer = sTcpPeer;
        o.peerAcc.append(sTcpAcc);
        o.inC = sInC;
        o.outC = sOutC;
        o.inS = sInS;
        o.outS = sOutS;
        o.held = sHeld;
        o.pcscf = sPcscf;
        o.pcscfPortS = sPcscfPortS;
        if (sameServerPort) {
            if (o.sockS != null) {
                if (sIpsec != null) {
                    try {
                        sIpsec.removeTransportModeTransforms(o.sockS);
                    } catch (Exception ignored) {
                        // closing it is what matters
                    }
                }
                o.sockS.close();
                o.sockS = null;
            }
            closeFd(o.tcpS);
            o.tcpS = null;
        }
        sSockC = sSockS = null;
        sTcpClient = null;
        sTcpClientAcc.setLength(0);
        sTcpS = sTcpC = sTcpPeer = null;
        sTcpAcc.setLength(0);
        sReplyTcp = false;
        sOutC = sInC = sOutS = sInS = null;
        sHeld = null;
        /* The next startListen() makes a new thread; this one then sees
         * that it is no longer the listener and ends. */
        sListen = null;
        sOldIdleAtMs = 0;
        sOld.add(o);
        while (sOld.size() > MAX_OLD) {
            sOld.remove(0).close(sIpsec);
        }
        JoanTrace.note("app old transport kept for the call; now "
                + sOld.size());
    }

    private static void closeOldLocked() {
        for (OldTransport o : sOld) {
            o.close(sIpsec);
        }
        sOld.clear();
    }

    /** Read the kept transports, and close them once no call needs them. */
    private static void pollOld() {
        if (sOld.isEmpty()) {
            return;
        }
        for (OldTransport o : sOld) {
            String rx = o.poll();
            if (rx == null) {
                continue;
            }
            JoanTrace.note("app received on the old transport: "
                    + (rx.startsWith("SIP/2.0 ") ? "reply"
                            : JoanSipBuilder.requestMethod(rx)));
            sRxOld.set(o);
            try {
                handleInbound(rx);
            } finally {
                sRxOld.remove();
            }
        }
        long now = System.currentTimeMillis();
        if (inCall()) {
            sOldIdleAtMs = 0;
        } else if (sOldIdleAtMs == 0) {
            sOldIdleAtMs = now;
        } else if (now - sOldIdleAtMs > OLD_LINGER_MS) {
            synchronized (LOCK) {
                closeOldLocked();
            }
            JoanTrace.note("app old transport closed");
        }
    }

    /**
     * Tell the peer of every call where we are now: an UPDATE carries our
     * current Contact, which replaces the one its dialog has.
     */
    private static void refreshTargets(String why) {
        java.util.List<String> cids = new java.util.ArrayList<>();
        synchronized (LOCK) {
            if (sCall && sDlg != null) {
                cids.add(sDlg.callId);
            }
            if (sParked != null && sParked.dlg != null) {
                cids.add(sParked.dlg.callId);
            }
        }
        if (cids.isEmpty()) {
            return;
        }
        Thread t = new Thread(() -> {
            for (String cid : cids) {
                JoanTrace.note("app contact update: " + why);
                String r = "";
                for (int i = 0; i < 3 && dialogAlive(cid); i++) {
                    r = checkDialog(cid);
                    if (r.startsWith("OK") || r.startsWith("ERR update 4")
                            && !r.contains("retry") && !r.endsWith("491")
                            || r.endsWith("501")) {
                        break;
                    }
                    try {
                        Thread.sleep(r.contains("retry") ? 0 : 3000);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                if (r.endsWith("405") || r.endsWith("501")) {
                    /* No UPDATE there. A re-INVITE moves the target too. */
                    r = reInviteLive(callHeld(cid), cid);
                }
                JoanTrace.note("app contact update result=" + r);
            }
        }, "joan-sip-contact");
        t.setDaemon(true);
        t.start();
    }

    /** One UPDATE: a refresh if the call lives, its end if the peer has
     * already forgotten it. */
    private static String checkDialog(String cid) {
        String r = sendSessionUpdate(cid);
        if (r.startsWith("OK") && cid.equals(sSeCallId)) {
            sessionTimerRearm("refreshed");
        } else if ("ERR update 481".equals(r)) {
            endDeadDialog(cid);
        }
        return r;
    }

    /**
     * The peer answered 481: it has no such call (RFC 5057 s5.1). There is
     * nobody to send a BYE to, only a screen to clear.
     */
    private static void endDeadDialog(String cid) {
        synchronized (LOCK) {
            if (sParked != null && sParked.dlg != null
                    && cid.equals(sParked.dlg.callId)) {
                sParked = null;
            } else if (sCall && sDlg != null && cid.equals(sDlg.callId)) {
                clearLiveLocked("peer has no such call");
            } else {
                return;
            }
        }
        JoanTrace.note("app call already over at the far end; ending it");
        JoanMmTelFeature.onDialogEnded(cid);
    }

    /** The live call is over; a parked one takes its place. */
    private static void clearLiveLocked(String why) {
        sCall = false;
        sLiveHeld = false;
        sessionTimerStop(why);
        JoanMedia.stop();
        if (sParked != null) {
            loadLocked(sParked);
            sParked = null;
            sCall = true;
            sLiveHeld = true;
        }
    }

    /** Hearing nothing for this long is worth one question. */
    private static final long SILENCE_MS = 8_000L;
    private static final long PROBE_EVERY_MS = 30_000L;
    private static volatile long sProbedAtMs;
    /** A call whose peer does not take UPDATE. */
    private static volatile String sNoProbe;

    /**
     * Ask whether the call still exists when nothing has been heard. Only
     * the answer 481 ends it: a silent call can be a perfectly good one.
     */
    private static void probeIfSilent() {
        long now = System.currentTimeMillis();
        String cid = currentCallId();
        if (!sCall || sLiveHeld || cid == null || cid.equals(sNoProbe)
                || now - sProbedAtMs < PROBE_EVERY_MS
                || JoanMedia.silentForMs() < SILENCE_MS) {
            return;
        }
        sProbedAtMs = now;
        Thread t = new Thread(() -> {
            String r = checkDialog(cid);
            JoanTrace.note("app nothing heard; asked the far end: " + r);
            if (r.endsWith("405") || r.endsWith("501")) {
                sNoProbe = cid;
            }
        }, "joan-sip-probe");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Move a live call onto the address the registration just moved to.
     *
     * <p>Off-thread: this sends a re-INVITE and waits for its final
     * response, and adopt() is called from the registration path.
     *
     * <p>Every failure here ends the call. That is the point -- the
     * alternative is a call that looks connected and carries nothing,
     * which is the state this whole path exists to get out of.
     */
    private static void migrateCallToNewAddress(final InetAddress from,
                                                final InetAddress to,
                                                final String callId) {
        JoanTrace.note("app local address changed during a call; migrating"
                + " fam=" + (to instanceof Inet6Address ? "v6" : "v4")
                + " cid=" + callId);
        new Thread(() -> {
            try {
                if (callId == null || !dialogAlive(callId)) {
                    JoanTrace.note("app migrate: dialog already gone");
                    return;
                }
                /* Rebind the media first. The re-INVITE tells the peer to
                 * send here, and we want to be listening before it does
                 * rather than dropping the first seconds of audio. */
                boolean media = startMediaForActiveCall();
                if (!media) {
                    JoanTrace.note("app migrate: media would not restart;"
                            + " ending call");
                    hangup(callId);
                    return;
                }
                /* A re-INVITE is a target refresh: its Contact and its SDP
                 * both carry the new address, which is what moves the
                 * peer's signalling and its media together. */
                String r = reInviteLive(liveHeld(), callId);
                if (r != null && r.startsWith("OK")) {
                    JoanTrace.note("app migrate: call moved to the new"
                            + " address");
                    return;
                }
                JoanTrace.note("app migrate: re-INVITE failed (" + r
                        + "); ending call");
                hangup(callId);
            } catch (Throwable t) {
                JoanTrace.note("app migrate " + t.getClass().getSimpleName()
                        + "; ending call");
                try {
                    hangup(callId);
                } catch (Throwable ignored) {
                    // nothing left to do
                }
            }
        }, "joan-sip-migrate").start();
    }

    static String invite(String dest) {
        return invite(dest, false, false);
    }

    static String invite(String dest, boolean conferenceFocus) {
        return invite(dest, conferenceFocus, false);
    }

    /**
     * @param conferenceFocus true while merging: the INVITE creates the
     * focus dialog, a THIRD dialog beside the two held legs, so the
     * two-call admission guard must not apply to it (that guard is what
     * made merge() refuse the state it itself requires).
     * @param oirRestricted the user asked to withhold their number on
     * this call. Per-call rather than global: it comes off this call's
     * ImsCallProfile, and the retries below carry it onto each fresh
     * dialog because a 420 or a 302 must not unmask a caller.
     */
    /** An INVITE of ours is out and has no final answer yet. */
    private static volatile boolean sDialing;
    /** The user ended that call; the INVITE loop owes the network a CANCEL. */
    private static volatile boolean sCancelWanted;

    /**
     * End a call that is still being set up.
     *
     * <p>Until this existed, hanging up before the far end answered sent
     * nothing at all: {@link #hangup} needs a dialog, and there is none
     * before the 200. The INVITE stayed alive in the network, the other
     * phone went on ringing, and when it was answered this side ACKed and
     * opened the microphone on a call its user had ended. Measured on
     * the V50, LG U+, 2026-12-16: hung up three seconds into ringing,
     * answered twelve seconds after that.
     *
     * @return whether there was a call being set up to end
     */
    static boolean cancelDial() {
        if (!sDialing) {
            return false;
        }
        sCancelWanted = true;
        JoanTrace.note("app hangup while dialing; CANCEL owed");
        return true;
    }

    static String invite(String dest, boolean conferenceFocus,
                         boolean oirRestricted) {
        return invite(dest, conferenceFocus, oirRestricted, null);
    }

    static String invite(String dest, boolean conferenceFocus,
                         boolean oirRestricted, DialProgress progress) {
        sCancelWanted = false;
        sDialing = true;
        try {
            return inviteLoop(dest, conferenceFocus, oirRestricted, progress);
        } finally {
            sEarly = null;
            sDialing = false;
            sCancelWanted = false;
        }
    }

    private static String inviteLoop(String dest, boolean conferenceFocus,
                                     boolean oirRestricted,
                                     DialProgress progress) {
        if (!sReg) {
            return "ERR call before register";
        }
        if (sPublicId == null || sPublicId.isEmpty()) {
            return "ERR no public identity";
        }
        boolean addingSecond;
        synchronized (LOCK) {
            if (conferenceFocus) {
                addingSecond = false;
            } else {
                if (sCall && sParked != null) {
                    return "ERR two calls";
                }
                if (sCall && !sLiveHeld) {
                    return "ERR hold first";
                }
                addingSecond = sCall && sLiveHeld;
            }
        }
        JoanSipBuilder.Id id = new JoanSipBuilder.Id(
                sId.impi, sPublicId, sId.realm, sId.localIp,
                sId.viaPort, sId.contactPort, sId.imei);
        /* Where the handset is now, not where it registered. */
        try {
            String pani = JoanAppRegister.paniNow(sApp, sPani);
            if (pani != null && !pani.equals(sPani)) {
                synchronized (LOCK) {
                    sPani = pani;
                }
                JoanTrace.note("dial: access info refreshed cell="
                        + (pani.indexOf(";utran-cell-id-3gpp=") > 0
                                ? "yes" : "no"));
            }
        } catch (Throwable t) {
            // The registered value stands.
        }
        /* A local number says whose plan it is local to, where the
         * carrier wants that said. */
        String shaped = JoanSipBuilder.dialUri(dest, sId.realm,
                JoanSipBuilder.dialFormat());
        if (shaped != null && !shaped.equals(dest)) {
            JoanTrace.note("dial: local number, format="
                    + JoanSipBuilder.dialFormat());
            dest = shaped;
        }
        JoanSipBuilder.Dialog dlg = new JoanSipBuilder.Dialog();
        dlg.privacyId = oirRestricted;
        boolean secAgree = true;
        /* One 422 retry only. A core that answers the value it just
         * demanded with another 422 is not going to agree to anything,
         * and retrying forever would hold the dial screen open. */
        boolean seRetried = false;
        /* One redirect only. A core that 302s us back into another 302 is
         * a routing loop, and RFC 3261 s8.1.3.4 leaves the depth to the
         * UAC; one hop covers number portability without risking it. */
        boolean seRedirected = false;
        final String inviteRoute = sServiceRoute;
        String msg = JoanSipBuilder.buildInvite(id, dlg, dest, inviteRoute,
                sSecVerify, RTP_PORT, sPani, secAgree);
        if (msg == null) {
            return "ERR build invite";
        }
        sInviteAcks.begin(dlg.callId, dlg.cseq, dlg, "", "", dest,
                inviteRoute);
        InviteWait wait = new InviteWait(dlg.callId, dlg.cseq);
        registerInviteWait(wait);
        byte[] pkt = msg.getBytes(StandardCharsets.US_ASCII);
        JoanTrace.note("app invite built bytes=" + pkt.length
                + (dlg.sessionId == null ? "" : " sid=" + dlg.sessionId));
        try {
            send(sSockC, sPcscf, sPcscfPortS, pkt);
        } catch (Exception e) {
            clearInviteWait(wait);
            return "ERR invite send";
        }
        long deadline = System.currentTimeMillis() + sInviteTimeoutMs;
        String toHdr = "";
        String fromHdr = "";
        String target = dest;
        String route;
        /* The INVITE now outstanding, which a retry replaces. */
        String liveInvite = msg;
        boolean sawProvisional = false;
        boolean cancelAnswered = false;
        int cancelTx = 0;
        long cancelAtMs = 0;
        final long ringDeadline = System.currentTimeMillis() + RING_TIMEOUT_MS;
        /* Nobody answered: ours to cancel, or the other phone rings on. */
        boolean timedOut = false;
        boolean moved = false;
        Early early = new Early(dlg, wait.cseq, progress);
        sEarly = early;
        while (true) {
            if (System.currentTimeMillis() >= deadline) {
                if (timedOut || sCancelWanted || !sawProvisional) {
                    break;
                }
                timedOut = true;
                deadline = System.currentTimeMillis() + 5000;
                JoanTrace.note("app invite unanswered; CANCEL owed");
            }
            if (sInviteWaits.get(wait.callId + "#" + wait.cseq) != wait) {
                /* The binding went and took this transaction with it; no
                 * answer can reach us any more. */
                JoanTrace.note("app invite lost with the binding");
                break;
            }
            if (sId != null && sId.viaPort != id.viaPort) {
                /* The registration was refreshed while this rings. What we
                 * send from here on leaves from the new ports. */
                id = idSnapshot();
                moved = true;
            }
            if (early.updated) {
                early.updated = false;
                early.tell();
            }
            /* RFC 3261 s9.1: no CANCEL before a provisional response --
             * until then the next hop may not have the INVITE to cancel.
             * Over UDP the CANCEL is ours to retransmit until answered. */
            if ((sCancelWanted || timedOut) && sawProvisional
                    && !cancelAnswered
                    && cancelTx < 4
                    && System.currentTimeMillis() - cancelAtMs >= 1000) {
                String cancel = JoanSipBuilder.buildCancel(liveInvite);
                cancelAtMs = System.currentTimeMillis();
                cancelTx++;
                try {
                    if (cancel == null) {
                        throw new IllegalStateException("no cancel");
                    }
                    send(sSockC, sPcscf, sPcscfPortS,
                            cancel.getBytes(StandardCharsets.US_ASCII));
                    JoanTrace.note("app CANCEL sent try=" + cancelTx);
                } catch (Exception e) {
                    JoanTrace.note("app CANCEL send fail");
                }
                if (cancelTx == 1 && !timedOut) {
                    /* Timer F: the 487 follows within 64*T1 or not at all. */
                    deadline = System.currentTimeMillis() + 32000;
                }
            }
            String rx = pollReply(wait, Math.min(400,
                    deadline - System.currentTimeMillis()));
            if (rx == null) {
                continue;
            }
            JoanSipBuilder.Reply p = JoanSipBuilder.parseReply(rx);
            if (p == null) {
                continue;
            }
            /* A refusal with only a status code is undiagnosable: the
             * Viettel core 400s our INVITE and the trace could not say
             * which thing it found wrong. The reason phrase and any
             * Warning header usually name it, and cost one line. */
            String inviteWarn = p.status >= 300
                    ? JoanSipBuilder.header(rx, "Warning") : null;
            JoanTrace.note("app invite reply=" + p.status
                    + (p.status >= 300 && p.reason != null
                            && !p.reason.isEmpty() ? " " + p.reason : "")
                    + (inviteWarn != null
                            ? " warn=\"" + inviteWarn + "\"" : ""));
            JoanSipBuilder.learnSessionId(dlg, rx);
            if (JoanSipBuilder.cseqForMethod(rx, "CANCEL") >= 0) {
                /* The answer to our CANCEL shares the INVITE's CSeq
                 * number, and its 200 must not be read as the call
                 * being answered. */
                if (p.status >= 200) {
                    cancelAnswered = true;
                }
                continue;
            }
            if (p.status >= 100 && p.status < 200) {
                sawProvisional = true;
                if (p.status > 100) {
                    if (!sCancelWanted && !timedOut) {
                        deadline = ringDeadline;
                    }
                    onProvisional(early, id, dest, inviteRoute, p.status, rx);
                }
                continue;
            }
            if (p.status >= 200 && p.status < 300) {
                toHdr = nullToEmpty(JoanSipBuilder.header(rx, "To"));
                fromHdr = nullToEmpty(JoanSipBuilder.header(rx, "From"));
                String c = JoanSipBuilder.header(rx, "Contact");
                if (c != null) {
                    target = JoanSipBuilder.contactUri(c);
                }
                route = JoanSipBuilder.routeSet(rx, true, inviteRoute);
                if (sCancelWanted || timedOut) {
                    /* Answered before the CANCEL took effect -- RFC 3261
                     * s9.1 says what then: the call exists, so complete
                     * it properly and end it with a BYE. */
                    sendAck2xx(id, dlg, target, route, toHdr, fromHdr,
                            wait.cseq);
                    synchronized (LOCK) {
                        sDlg = dlg;
                        sTarget = target;
                        sRoute = route;
                        sToHdr = toHdr;
                        sFromHdr = fromHdr;
                        sCall = true;
                    }
                    clearInviteWait(wait);
                    JoanTrace.note("app invite answered after hangup; BYE");
                    hangup();
                    return sCancelWanted ? "ERR cancelled"
                            : "ERR invite timeout";
                }
                JoanSipBuilder.Media media = JoanSipBuilder.parseSdp(rx);
                boolean fromEarly = media == null && early.media != null
                        && early.tag.equals(JoanSipBuilder.extractToTag(rx));
                if (fromEarly) {
                    /* A reliable 18x carried the answer and was PRACKed,
                     * so the 200 need not repeat it (RFC 3262 s5). */
                    media = early.media;
                }
                /* The answer names the codec that was actually selected.
                 * We only speak PCMU; streaming u-law into anything else
                 * is noise in both directions and reports no error. ACK
                 * first so the dialog is well formed, then hang it up. */
                String enc = media == null ? "" : media.codecName;
                JoanSipBuilder.Codec answered = media == null ? null
                        : fromEarly ? early.codec
                        : media.codec(media.payloadType);
                JoanSipBuilder.Capability answeredCap =
                        JoanSipBuilder.capabilityFor(answered);
                if (media != null && media.payloadType != 0
                        && answeredCap == null) {
                    JoanTrace.note("app invite answered pt="
                            + media.payloadType + " (" + enc
                            + "); not implemented");
                    sendAck2xx(id, dlg, target, route, toHdr, fromHdr,
                            wait.cseq);
                    synchronized (LOCK) {
                        sDlg = dlg;
                        sTarget = target;
                        sRoute = route;
                        sToHdr = toHdr;
                        sFromHdr = fromHdr;
                        sCall = true;
                    }
                    clearInviteWait(wait);
                    hangup();
                    return "ERR unsupported codec " + media.payloadType;
                }
                if (!sendAck2xx(id, dlg, target, route, toHdr, fromHdr,
                        wait.cseq)) {
                    clearInviteWait(wait);
                    return "ERR ack send";
                }
                synchronized (LOCK) {
                    if (addingSecond) {
                        sParked = snapLocked();
                    }
                    dlg.remoteTag = JoanSipBuilder.tagOf(toHdr);
                    dlg.remoteCseq = 0;
                    sDlg = dlg;
                    sDest = dest;
                    sTarget = target;
                    sRoute = route;
                    sToHdr = toHdr;
                    sFromHdr = fromHdr;
                    sOurToTag = JoanSipBuilder.tagOf(fromHdr);
                    sCall = true;
                    sLiveHeld = false;
                    if (media == null) {
                        /* Not the previous call's address. */
                        sMediaIp = null;
                    } else {
                        try {
                            sMediaIp = InetAddress.getByName(media.ip);
                            sMediaPort = media.port;
                            sMediaRtcpPort = media.rtcpPort;
                            sMediaMux = media.mux;
                            sMediaPt = media.payloadType;
                            sMediaAmrWb = JoanSipBuilder.amrWideband(answered);
                            sMediaAmrBitrate = JoanSipBuilder.amrBitrate(answered);
                            sMediaAmrOct = JoanSipBuilder.amrOctetAligned(answered);
                            sMediaAmrMaxMode = answered == null
                                    ? -1 : answered.maxAmrMode();
                            JoanSipBuilder.Codec te =
                                    JoanSipBuilder.telephoneEventFor(
                                            media, answered);
                            sMediaTePt = te == null ? 0 : te.pt;
                            JoanTrace.note("app invite codec="
                                    + (enc.isEmpty() ? "PCMU" : enc)
                                    + " pt=" + media.payloadType
                                    + " fmtp=\"" + (answered == null
                                            ? "" : answered.fmtp) + "\""
                                    + " bitrate=" + sMediaAmrBitrate
                                    + " te_pt=" + sMediaTePt);
                        } catch (Exception e) {
                            sMediaIp = null;
                        }
                    }
                }
                sessionTimerArm(rx, true,
                        JoanSipBuilder.header(rx, "Allow"),
                        dlg == null ? null : dlg.callId);
                JoanTrace.note("app invite 200 media="
                        + (sMediaIp != null ? "yes" : "no")
                        + " mux=" + sMediaMux);
                if (moved) {
                    refreshTargets("answered after a refresh");
                }
                clearInviteWait(wait);
                return "OK";
            }
            if (p.status == 420 && secAgree && !sCancelWanted) {
                /* Bad Extension. Some proxy on the path did not understand
                 * an option tag; sec-agree is the only one we send, and it
                 * is hop-by-hop and should have been stripped by the
                 * P-CSCF. Retry once without it as a fresh transaction
                 * rather than failing the call. */
                String finalTo = nullToEmpty(JoanSipBuilder.header(rx, "To"));
                String finalFrom = nullToEmpty(JoanSipBuilder.header(rx, "From"));
                /* Request-URI and Route are the INVITE's, s17.1.1.3. */
                sendAckNon2xx(id, dlg, dest, inviteRoute, finalTo,
                        finalFrom, wait.cseq, dlg.branch);
                secAgree = false;
                JoanTrace.note("app invite 420; retrying without sec-agree");
                clearInviteWait(wait);
                dlg = new JoanSipBuilder.Dialog();
                dlg.privacyId = oirRestricted;
                String retry = JoanSipBuilder.buildInvite(id, dlg, dest,
                        inviteRoute, sSecVerify, RTP_PORT, sPani, false);
                if (retry == null) {
                    return "ERR build invite";
                }
                sInviteAcks.begin(dlg.callId, dlg.cseq, dlg, "", "",
                        dest, inviteRoute);
                wait = new InviteWait(dlg.callId, dlg.cseq);
                registerInviteWait(wait);
                try {
                    send(sSockC, sPcscf, sPcscfPortS,
                            retry.getBytes(StandardCharsets.US_ASCII));
                    liveInvite = retry;
                    sawProvisional = false;
                    early = new Early(dlg, wait.cseq, progress);
                    sEarly = early;
                } catch (Exception e) {
                    clearInviteWait(wait);
                    return "ERR invite send";
                }
                deadline = System.currentTimeMillis() + 30000;
                continue;
            }
            if (p.status == 422 && !seRetried && !sCancelWanted) {
                /* Session Interval Too Small, RFC 4028 s6. The core will
                 * not hold a session as short as we asked for and names
                 * the shortest it will. Retrying at that value is the
                 * whole point of the response; failing the call instead
                 * would mean a carrier with a Min-SE above our
                 * Session-Expires could never place a call at all. */
                int peerMin = JoanSessionTimer.parseMinSe(
                        JoanSipBuilder.header(rx, "Min-SE"));
                int raised = JoanSessionTimer.retryExpiresAfter422(
                        peerMin, SE_MAX_SEC);
                JoanTrace.note("app invite 422 min_se=" + peerMin
                        + " retry_at=" + raised);
                String finalTo = nullToEmpty(JoanSipBuilder.header(rx, "To"));
                String finalFrom = nullToEmpty(JoanSipBuilder.header(rx, "From"));
                /* Request-URI and Route are the INVITE's, s17.1.1.3. */
                sendAckNon2xx(id, dlg, dest, inviteRoute, finalTo,
                        finalFrom, wait.cseq, dlg.branch);
                clearInviteWait(wait);
                if (raised <= 0) {
                    return "ERR invite 422";
                }
                /* Only the offer changes; everything else about the
                 * retry is the 420 path's shape -- a fresh dialog and a
                 * fresh transaction, because the old one is finished. */
                seRetried = true;
                JoanSipBuilder.setSessionTimer(raised, raised,
                        JoanSipBuilder.sessionRefresher());
                dlg = new JoanSipBuilder.Dialog();
                dlg.privacyId = oirRestricted;
                String retry422 = JoanSipBuilder.buildInvite(id, dlg, dest,
                        inviteRoute, sSecVerify, RTP_PORT, sPani, secAgree);
                if (retry422 == null) {
                    return "ERR build invite";
                }
                sInviteAcks.begin(dlg.callId, dlg.cseq, dlg, "", "",
                        dest, inviteRoute);
                wait = new InviteWait(dlg.callId, dlg.cseq);
                registerInviteWait(wait);
                try {
                    send(sSockC, sPcscf, sPcscfPortS,
                            retry422.getBytes(StandardCharsets.US_ASCII));
                    liveInvite = retry422;
                    sawProvisional = false;
                    early = new Early(dlg, wait.cseq, progress);
                    sEarly = early;
                } catch (Exception e) {
                    clearInviteWait(wait);
                    return "ERR invite send";
                }
                deadline = System.currentTimeMillis() + 30000;
                continue;
            }
            if (p.status >= 300 && p.status < 400 && !seRedirected
                    && !sCancelWanted) {
                /* RFC 3261 s8.1.3.4: a redirect names where to go in
                 * Contact, and a UAC that treats it as a failure simply
                 * does not reach the callee. Cores use 302 for number
                 * portability and for routing a call to a different
                 * S-CSCF, so failing here is a call that could have
                 * connected and did not. */
                String redirTo = nullToEmpty(JoanSipBuilder.header(rx, "To"));
                String redirFrom = nullToEmpty(JoanSipBuilder.header(rx, "From"));
                String redirContact = JoanSipBuilder.header(rx, "Contact");
                String next = redirContact == null ? null
                        : JoanSipBuilder.contactUri(redirContact);
                sendAckNon2xx(id, dlg, dest, inviteRoute, redirTo,
                        redirFrom, wait.cseq, dlg.branch);
                clearInviteWait(wait);
                if (next == null || next.isEmpty() || next.equals(dest)) {
                    /* No Contact, or one pointing back where we already
                     * are. Following that is a loop, not a redirect. */
                    JoanTrace.note("app invite " + p.status
                            + " with no usable Contact; not following");
                    return "ERR invite " + p.status;
                }
                JoanTrace.note("app invite " + p.status + " redirect; retrying");
                seRedirected = true;
                dest = next;
                dlg = new JoanSipBuilder.Dialog();
                dlg.privacyId = oirRestricted;
                String redir = JoanSipBuilder.buildInvite(id, dlg, dest,
                        inviteRoute, sSecVerify, RTP_PORT, sPani, secAgree);
                if (redir == null) {
                    return "ERR build invite";
                }
                sInviteAcks.begin(dlg.callId, dlg.cseq, dlg, "", "",
                        dest, inviteRoute);
                wait = new InviteWait(dlg.callId, dlg.cseq);
                registerInviteWait(wait);
                try {
                    send(sSockC, sPcscf, sPcscfPortS,
                            redir.getBytes(StandardCharsets.US_ASCII));
                    liveInvite = redir;
                    sawProvisional = false;
                    early = new Early(dlg, wait.cseq, progress);
                    sEarly = early;
                } catch (Exception e) {
                    clearInviteWait(wait);
                    return "ERR invite send";
                }
                deadline = System.currentTimeMillis() + 30000;
                continue;
            }
            if (p.status >= 300) {
                String finalTo = nullToEmpty(JoanSipBuilder.header(rx, "To"));
                String finalFrom = nullToEmpty(JoanSipBuilder.header(rx, "From"));
                /* Request-URI and Route are the INVITE's, s17.1.1.3. */
                sendAckNon2xx(id, dlg, dest, inviteRoute, finalTo,
                        finalFrom, wait.cseq, dlg.branch);
                clearInviteWait(wait);
                if (timedOut && !sCancelWanted) {
                    return "ERR invite timeout";
                }
                if (sCancelWanted) {
                    /* 487 is the expected end; any other refusal ends
                     * the same call the user already ended. */
                    return "ERR cancelled";
                }
                if (p.status == 503) {
                    /* RFC 3261 s21.5.4: 503 is this server being
                     * unavailable, not the call being refused. Retry-After
                     * says for how long. Reporting it as a plain failure
                     * hides a transient from the user and from the log. */
                    int after = JoanSessionTimer.parseExpires(
                            JoanSipBuilder.header(rx, "Retry-After"));
                    JoanTrace.note("app invite 503 service unavailable"
                            + (after > 0 ? " retry_after=" + after + "s"
                                    : " (no Retry-After)"));
                    return "ERR invite 503"
                            + (after > 0 ? " retry_after=" + after : "");
                }
                /* A core that ends the call itself says 487 and puts why
                 * in Reason: KT's decline is 487 with cause=603. */
                int cause = JoanSipBuilder.reasonCause(rx);
                if (cause > 0) {
                    JoanTrace.note("app invite refusal cause=" + cause);
                }
                return "ERR invite " + p.status
                        + (cause > 0 ? " cause=" + cause : "");
            }
        }
        clearInviteWait(wait);
        return sCancelWanted ? "ERR cancelled" : "ERR invite timeout";
    }

    static void hangup() {
        hangup(currentCallId());
    }

    static void hangup(String sipCallId) {
        JoanSipBuilder.Dialog dlg;
        JoanSipBuilder.Id id;
        String target, route, toHdr, fromHdr;
        boolean parkedBye = false;
        synchronized (LOCK) {
            if (sipCallId != null && sParked != null && sParked.dlg != null
                    && sipCallId.equals(sParked.dlg.callId)) {
                dlg = sParked.dlg;
                target = sParked.target != null && !sParked.target.isEmpty()
                        ? sParked.target : sParked.dest;
                route = sParked.route;
                toHdr = sParked.toHdr;
                fromHdr = sParked.fromHdr;
                sParked = null;
                parkedBye = true;
            } else {
                if (!sCall || sId == null) {
                    sCall = false;
                    return;
                }
                dlg = sDlg;
                if (dlg == null) {
                    sCall = false;
                    return;
                }
                if (sipCallId != null && dlg.callId != null
                        && !sipCallId.equals(dlg.callId)) {
                    return;
                }
                target = sTarget != null && !sTarget.isEmpty() ? sTarget : sDest;
                route = sRoute;
                toHdr = sToHdr;
                fromHdr = sFromHdr;
                sCall = false;
                sLiveHeld = false;
                if (sParked != null) {
                    loadLocked(sParked);
                    sParked = null;
                    sCall = true;
                    sLiveHeld = true;
                }
            }
            id = new JoanSipBuilder.Id(sId.impi, sPublicId, sId.realm,
                    sId.localIp, sId.viaPort, sId.contactPort, sId.imei);
        }
        if (target == null || target.isEmpty()) {
            JoanTrace.note("app BYE skipped no target");
            return;
        }
        String bye = JoanSipBuilder.buildBye(id, dlg, target, route,
                sSecVerify, toHdr, fromHdr);
        NonInviteWait w = new NonInviteWait(dlg.callId, dlg.cseq + 1, "BYE",
                null, null, null, null);
        String key = w.callId + "#BYE#" + w.cseq;
        sNonInviteWaits.put(key, w);
        byte[] pkt = bye.getBytes(StandardCharsets.US_ASCII);
        try {
            sendReply(pkt);
            JoanTrace.note(parkedBye ? "app BYE sent parked" : "app BYE sent");
        } catch (Exception e) {
            sNonInviteWaits.remove(key, w);
            JoanTrace.note("app BYE send fail");
            return;
        }
        Thread t = new Thread(() -> finishBye(key, w, pkt), "joan-sip-bye");
        t.setDaemon(true);
        t.start();
    }

    /**
     * See a BYE through: repeat it until it is answered, and say how it
     * was. Over UDP one lost packet otherwise leaves the other phone in a
     * call that has ended here (RFC 3261 s17.1.2.2, timers E and F).
     */
    private static void finishBye(String key, NonInviteWait w, byte[] pkt) {
        try {
            String rx = awaitResending(w, pkt, "BYE");
            JoanSipBuilder.Reply p = rx == null ? null
                    : JoanSipBuilder.parseReply(rx);
            JoanTrace.note(p == null ? "app BYE unanswered"
                    : "app BYE reply=" + p.status);
        } finally {
            sNonInviteWaits.remove(key, w);
        }
    }

    /** The final answer to a request already sent once, or null. */
    private static String awaitResending(NonInviteWait w, byte[] pkt,
                                         String what) {
        String key = w.callId + "#" + w.method + "#" + w.cseq;
        long end = System.currentTimeMillis() + 32000;
        long gap = 500;
        try {
            while (System.currentTimeMillis() < end) {
                String rx = w.replies.poll(gap,
                        java.util.concurrent.TimeUnit.MILLISECONDS);
                if (rx != null) {
                    JoanSipBuilder.Reply p = JoanSipBuilder.parseReply(rx);
                    if (p != null && p.status >= 200) {
                        return rx;
                    }
                    gap = 4000;
                    continue;
                }
                gap = Math.min(gap * 2, 4000);
                if (!sReg || sNonInviteWaits.get(key) != w) {
                    return null;
                }
                if (sTcpClient == null && !(sReplyTcp && sTcpPeer != null)) {
                    sendReply(pkt);
                    JoanTrace.note("app " + what + " sent again");
                }
            }
        } catch (Exception e) {
            JoanTrace.note("app " + what + " wait "
                    + e.getClass().getSimpleName());
        }
        return null;
    }

    static String answer() {
        String invite;
        synchronized (LOCK) {
            invite = sHeldInvite;
        }
        if (invite == null) {
            return "ERR no held invite";
        }
        if (sCall) {
            /* The framework holds the active call itself while accepting
             * the waiting one (switchWaitingOrHoldingAndActive). If that
             * hold already ran, a second re-INVITE here would complete a
             * handshake the tracker never started -- it desyncs its state
             * machine and every later unhold dies with "Call update is in
             * progress". Only hold if nobody else did. */
            if (!liveHeld() && !inFlightOn(currentCallId())) {
                String h = hold(currentCallId());
                if (h == null) {
                    h = "ERR hold first";
                }
                if (h == null || !h.startsWith("OK")) {
                    JoanTrace.note("app answer: hold first call failed: " + h);
                }
            } else if (!liveHeld()) {
                JoanTrace.note("app answer: hold already in flight (skip)");
            } else {
                JoanTrace.note("app answer: first call already held");
            }
            synchronized (LOCK) {
                sParked = snapLocked();
            }
        }
        JoanSipBuilder.Id id = new JoanSipBuilder.Id(
                sId.impi, sPublicId, sId.realm, sId.localIp,
                sId.viaPort, sId.contactPort, sId.imei);
        JoanSipBuilder.Media inOffer = JoanSipBuilder.parseSdp(invite);
        JoanSipBuilder.Codec chosen = JoanSipBuilder.selectAnswerCodec(inOffer);
        String sdp = JoanSipBuilder.sdpAnswer(sId.localIp, RTP_PORT,
                inOffer, chosen);
        String tag = sRingingToTag;
        if (tag == null || tag.isEmpty()) {
            tag = sOurToTag;
        }
        if (tag == null || tag.isEmpty()) {
            tag = String.format("%012x",
                    new java.security.SecureRandom().nextLong() & 0xffffffffffffL);
        }
        sOurToTag = tag;
        /* RFC 4028 s8.2: the UAS settles the interval and says who
         * refreshes. A peer that asked for nothing gets nothing back --
         * putting a Session-Expires in a 2xx the caller never asked for
         * commits it to refreshes it does not know it owes. */
        int seAsked = JoanSessionTimer.parseExpires(
                JoanSipBuilder.header(invite, "Session-Expires"));
        boolean seWanted = seAsked > 0
                && JoanSessionTimer.peerSupportsTimer(
                        JoanSipBuilder.header(invite, "Supported"),
                        JoanSipBuilder.header(invite, "Require"));
        int seAgreed = 0;
        int seRefresher = JoanSessionTimer.REFRESHER_UNKNOWN;
        String seHeaders = "";
        if (seWanted && JoanSipBuilder.sessionExpiresSec() > 0) {
            int tooSmall = JoanSessionTimer.rejectBelowMinSe(
                    seAsked, JoanSipBuilder.sessionMinSeSec());
            if (tooSmall > 0) {
                /* Below our Min-SE. 422 names the value we will accept,
                 * which is the only answer that lets the caller retry
                 * into something that works. */
                JoanTrace.note("app ANSWER 422 session-interval-too-small"
                        + " asked=" + seAsked + " min_se=" + tooSmall);
                try {
                    sendReply(buildResponse(invite, 422,
                            "Session Interval Too Small", id, tag, null,
                            "Min-SE: " + tooSmall + "\r\n")
                            .getBytes(StandardCharsets.US_ASCII));
                } catch (Exception ignored) {
                    // the caller will time out either way
                }
                return "ERR session interval too small";
            }
            seAgreed = seAsked > SE_MAX_SEC ? SE_MAX_SEC : seAsked;
            seRefresher = JoanSessionTimer.uasRefresher(
                    JoanSessionTimer.parseRefresher(
                            JoanSipBuilder.header(invite, "Session-Expires")),
                    JoanSipBuilder.sessionRefresher());
            seHeaders = JoanSipBuilder.sessionTimerAnswerHeaders(
                    seAgreed, seRefresher);
        }
        String resp = buildResponse(invite, 200, "OK", id, tag, sdp,
                seHeaders.isEmpty() ? null : seHeaders);
        try {
            sendReply(resp.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            return "ERR answer send";
        }
        JoanSipBuilder.Media media = JoanSipBuilder.parseSdp(invite);
        synchronized (LOCK) {
            sCall = true;
            sLiveHeld = false;
            sHeldInvite = null;
            /* UAS dialog: From is our To+tag, To is the INVITE From.
             * Without this, hangup() has no dialog and sends no BYE. */
            JoanSipBuilder.Dialog dlg = new JoanSipBuilder.Dialog();
            dlg.callId = JoanSipBuilder.header(invite, "Call-ID");
            dlg.cseq = 0;
            /* Mirror, as the 200 already did: a Session-ID on our BYE
             * only if the caller opened the session with one. */
            String peerSid = JoanSipBuilder.peerSessionId(invite);
            if (!peerSid.isEmpty() && JoanSipBuilder.sendSessionId()) {
                dlg.sessionId = JoanSipBuilder.sessionIdFor(dlg.callId);
                dlg.sessionIdRemote = peerSid;
            }
            dlg.fromTag = tag;
            dlg.remoteTag = JoanSipBuilder.tagOf(
                    JoanSipBuilder.header(invite, "From"));
            dlg.remoteCseq = JoanSipBuilder.cseqForMethod(invite, "INVITE");
            dlg.sdpSess = JoanSipBuilder.originSess(sdp);
            sDlg = dlg;
            sInvite200 = resp;
            String invTo = JoanSipBuilder.header(invite, "To");
            if (invTo == null) {
                invTo = "";
            }
            if (invTo.indexOf("tag=") < 0) {
                invTo = invTo + ";tag=" + tag;
            }
            sFromHdr = invTo;
            sToHdr = JoanSipBuilder.header(invite, "From");
            String c = JoanSipBuilder.header(invite, "Contact");
            sTarget = c != null ? JoanSipBuilder.contactUri(c) : "";
            /* The callee keeps the order the INVITE recorded. */
            sRoute = JoanSipBuilder.routeSet(invite, false, sServiceRoute);
            sDest = sTarget;
            if (media != null) {
                try {
                    sMediaIp = InetAddress.getByName(media.ip);
                    sMediaPort = media.port;
                    sMediaRtcpPort = media.rtcpPort;
                    sMediaMux = media.mux;
                } catch (Exception ignored) {
                    sMediaIp = null;
                }
            }
            /* The inbound path never recorded a codec, so every answered
             * call ran as PCMU whatever was negotiated. It now carries the
             * selection, the same way the outbound path carries what the
             * answer chose. */
            sMediaPt = chosen == null ? 0 : chosen.pt;
            sMediaAmrWb = JoanSipBuilder.amrWideband(chosen);
            sMediaAmrBitrate = JoanSipBuilder.amrBitrate(chosen);
            sMediaAmrOct = JoanSipBuilder.amrOctetAligned(chosen);
            sMediaAmrMaxMode = chosen == null ? -1 : chosen.maxAmrMode();
            /* The answer we just built echoed the peer's event type at the
             * chosen codec's clock rate; send digits on that same one. */
            JoanSipBuilder.Codec te =
                    JoanSipBuilder.telephoneEventFor(media, chosen);
            sMediaTePt = te == null ? 0 : te.pt;
        }
        JoanTrace.note("app ANSWER 200 codec="
                + (chosen == null ? "PCMU" : chosen.name)
                + " pt=" + (chosen == null ? 0 : chosen.pt)
                + " fmtp=\"" + (chosen == null ? "" : chosen.fmtp) + "\""
                + " bitrate=" + sMediaAmrBitrate
                + " te_pt=" + sMediaTePt
                + " session_expires=" + seAgreed);
        if (seAgreed > 0) {
            sSeAgreedSec = seAgreed;
            sSeRefresher = seRefresher;
            sSeWeAreUac = false;
            sSePeerAllow = JoanSipBuilder.header(invite, "Allow");
            sSeCallId = JoanSipBuilder.header(invite, "Call-ID");
            sessionTimerRearm("negotiated as UAS");
            sessionTimerStartThread();
        } else {
            sessionTimerStop("inbound call is not timed");
        }
        return "OK";
    }

    /**
     * Refuse a ringing inbound call.
     *
     * <p>Every path here is traced, including both failures. It used to
     * trace none of them and return a String its only caller discarded on
     * a detached thread, so a declined call left the log completely
     * silent -- and a 603 that went out looked exactly like a
     * {@code sHeldInvite} that was already null and sent nothing, which
     * is the case where the caller keeps hearing ringback until the
     * network gives up on us. Observed on the bench 2026-09-18: a
     * declined call, and nothing in the trace between the INVITE and the
     * next one.
     */
    static String reject(int code) {
        String invite;
        synchronized (LOCK) {
            invite = sHeldInvite;
            sHeldInvite = null;
        }
        if (invite == null) {
            JoanTrace.note("app reject " + code
                    + ": no held INVITE, nothing sent");
            return "ERR no held invite";
        }
        String tag = sRingingToTag != null ? sRingingToTag
                : (sOurToTag != null ? sOurToTag : "rej");
        String resp = buildResponse(invite, code,
                code == 603 ? "Decline" : "Busy Here", sId, tag, null);
        try {
            sendReply(resp.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            JoanTrace.note("app reject " + code + " send "
                    + e.getClass().getSimpleName());
            return "ERR reject send";
        }
        JoanTrace.note("app reject " + code + " sent tag="
                + (sRingingToTag != null ? "ringing"
                        : (sOurToTag != null ? "ours" : "synth")));
        return "OK";
    }

    /**
     * Conference merge, following the stock LG model (extract-only RE):
     * the network hosts the bridge. We INVITE the carrier's conference
     * focus (tConfURI, or the 3GPP factory URI when the profile leaves
     * it empty), then REFER each held leg into the focus with Replaces,
     * then SUBSCRIBE the conference event package so NOTIFYs track the
     * participants. Nothing here mixes audio locally.
     *
     * Sequence (StateIDLE_MergeConf + ConferenceRefer + SubscribeConferenceState):
     *   1. hold both legs (they arrive held from the framework)
     *   2. INVITE focus -> 200 (the conference exists)
     *   3. REFER leg A: Refer-To: <focus;method=INVITE?Replaces=...>
     *   4. REFER leg B likewise
     *   5. SUBSCRIBE conference-info on the focus dialog
     *
     * The REFERs are fire-and-verify: a 202 from the far end starts the
     * transfer; the focus sends NOTIFYs (or re-INVITEs) that end the
     * replaced dialogs. We do not block on the transfer completing.
     */
    static String merge(Context ctx, String mcc, String mnc) {
        if (!sReg) {
            return "ERR conference before register";
        }
        JoanCarrierProfile prof = JoanCarrierProfile.forNetwork(ctx, mcc, mnc);
        return merge(prof);
    }

    private static volatile boolean sMergeBusy;

    static String merge(JoanCarrierProfile prof) {
        if (sMergeBusy) {
            return "ERR merge in progress";
        }
        sMergeBusy = true;
        try {
            return mergeLocked(prof);
        } finally {
            sMergeBusy = false;
        }
    }

    private static String mergeLocked(JoanCarrierProfile prof) {
        Leg live;
        Leg parked;
        synchronized (LOCK) {
            if (!sCall || sDlg == null) {
                return "ERR no call to merge";
            }
            if (sParked == null) {
                return "ERR merge needs two calls";
            }
            live = snapLocked();
            parked = sParked;
        }
        if (!live.held) {
            /* AOSP ImsCall.merge(): when skipHoldBeforeMerge is false the
             * framework issues hold() and retries merge on hold success;
             * when true (or the race window) the active leg may still be
             * ACTIVE. The merge itself must not depend on that timing:
             * hold the live leg here, without notifying the framework a
             * second time (it already believes the hold state). */
            String r = hold(currentCallId());
            if (r == null || !r.startsWith("OK")) {
                JoanTrace.note("conf merge hold failed: " + r);
                return "ERR hold " + r;
            }
            synchronized (LOCK) {
                live = snapLocked();
                parked = sParked;
            }
        }
        JoanSipBuilder.Id id = new JoanSipBuilder.Id(
                sId.impi, sPublicId, sId.realm, sId.localIp,
                sId.viaPort, sId.contactPort, sId.imei);
        String focus = prof.confUri;
        if (focus == null || focus.isEmpty()) {
            return "ERR no conference focus uri";
        }
        JoanTrace.note("conf merge focus=" + focus
                + (prof.srcKey != null ? " (" + prof.srcKey + ")" : ""));

        /* 1. Create the conference by INVITing the focus as a THIRD,
         * separately owned leg. The original two dialogs stay untouched:
         * the far ends are REFER-red into the focus (RFC 4579 5.10), and
         * only the transfer notifications retire them. */
        FocusLeg focusLeg = inviteFocus(focus);
        if (focusLeg == null) {
            JoanTrace.note("conf merge focus invite failed");
            String rr = resume(currentCallId());
            JoanTrace.note("conf focus refusal resume: " + rr);
            return "ERR focus invite";
        }
        /* 2. REFER each original leg's participant into the focus. RFC
         * 4579 5.10: the REFER goes TO the focus; its Refer-To names the
         * remote participant with an escaped Replaces naming the ORIGINAL
         * point-to-point dialog, so the focus replaces that dialog. A 202
         * only means "request accepted": success is the refer-subscription
         * NOTIFY's final sipfrag (RFC 3515 2.4.8/2.4.9). */
        int confirmed = 0;
        boolean anyIrreversible = false;
        java.util.List<Leg> legs = new java.util.ArrayList<>(2);
        legs.add(parked);
        legs.add(live);
        String[] results = new String[2];
        for (int i = 0; i < legs.size(); i++) {
            Leg leg = legs.get(i);
            String referResult = referLegIntoFocus(id, focusLeg, leg,
                    prof.referSub);
            results[i] = referResult;
            JoanTrace.note("conf refer cid=" + leg.dlg.callId
                    + " -> " + referResult);
            if ("CONFIRMED".equals(referResult)) {
                confirmed++;
                anyIrreversible = true;
            } else if ("ACCEPTED".equals(referResult)) {
                /* 202 seen, final result unknown: NOT success. */
                anyIrreversible = true;
            }
        }
        if (confirmed == 0 && anyIrreversible) {
            retireFocus(focusLeg);
            return "ERR refer unconfirmed";
        }
        if (confirmed == 0) {
            retireFocus(focusLeg);
            String rr = resume(currentCallId());
            JoanTrace.note("conf refer refusal resume: " + rr);
            return "ERR refer refused";
        }
        /* 3. Subscribe the conference event package on the focus dialog
         * (stock Conference::SubscribeConferenceState). */
        if (prof.confSub) {
            String sub = JoanSipBuilder.buildConfSubscribe(id,
                    focusLeg.dlg, focusLeg.target != null
                    && !focusLeg.target.isEmpty()
                    ? focusLeg.target : focus,
                    focusLeg.route, sSecVerify, 21600);
            int subCseq = JoanSipBuilder.cseqForMethod(sub, "SUBSCRIBE");
            NonInviteWait subWait = new NonInviteWait(
                    focusLeg.dlg.callId, subCseq, "SUBSCRIBE",
                    JoanSipBuilder.branchOf(sub), null,
                    JoanSipBuilder.tagOf(focusLeg.fromHdr),
                    JoanSipBuilder.tagOf(focusLeg.toHdr));
            sNonInviteWaits.put(subWait.callId + "#SUBSCRIBE#"
                    + subWait.cseq, subWait);
            try {
                sendReply(sub.getBytes(StandardCharsets.US_ASCII));
                String subFinal = waitNonInviteFinal(subWait, 8000);
                JoanTrace.note("conf SUBSCRIBE final=" + subFinal);
            } catch (Exception e) {
                JoanTrace.note("conf SUBSCRIBE send fail");
            } finally {
                sNonInviteWaits.remove(subWait.callId + "#SUBSCRIBE#"
                        + subWait.cseq, subWait);
            }
        }
        synchronized (LOCK) {
            if ("CONFIRMED".equals(results[0])) {
                sMergedDialogIds.add(parked.dlg.callId);
                retireDialogLocked(parked.dlg.callId);
            }
            if ("CONFIRMED".equals(results[1])) {
                sMergedDialogIds.add(live.dlg.callId);
                retireDialogLocked(live.dlg.callId);
            }
            Leg survivor = null;
            if (confirmed == 1) {
                if (dialogAliveLocked(live.dlg.callId)) {
                    survivor = (sDlg != null
                            && live.dlg.callId.equals(sDlg.callId))
                            ? snapLocked() : live;
                } else if (dialogAliveLocked(parked.dlg.callId)) {
                    survivor = parked;
                }
            }
            loadLocked(focusLeg);
            sCall = true;
            sParked = confirmed == 2 ? null : survivor;
        }
        sConfFocusCallId = focusLeg.dlg.callId;
        JoanTrace.note("conf merge " + (confirmed == 2 ? "OK"
                : "OK partial") + " confirmed=" + confirmed);
        return confirmed == 2 ? "OK" : "OK partial confirmed=" + confirmed;
    }

    /** A merge transaction in progress, holding the focus dialog open. */
    private static final class FocusLeg extends Leg {
        boolean subscribed;
    }

    private static boolean liveHeldOf(Leg l) {
        return l != null && l.held;
    }

    private static boolean dialogAliveLocked(String cid) {
        if (cid == null) {
            return false;
        }
        if (sDlg != null && cid.equals(sDlg.callId)) {
            return sCall;
        }
        return sParked != null && sParked.dlg != null
                && cid.equals(sParked.dlg.callId);
    }

    private static void retireDialogLocked(String cid) {
        if (cid == null) {
            return;
        }
        if (cid.equals(sSeCallId)) {
            /* The timer belongs to this dialog. Leaving it armed would
             * have the next tick refresh, or hang up, a call that has
             * already gone. */
            sessionTimerStop("dialog retired");
        }
        if (sDlg != null && cid.equals(sDlg.callId)) {
            sCall = false;
            sDlg = null;
        }
        if (sParked != null && sParked.dlg != null
                && cid.equals(sParked.dlg.callId)) {
            sParked = null;
        }
    }

    private static void retireFocus(FocusLeg focusLeg) {
        try {
            String bye = JoanSipBuilder.buildBye(idSnapshot(), focusLeg.dlg,
                    focusLeg.target, focusLeg.route, sSecVerify,
                    focusLeg.toHdr, focusLeg.fromHdr);
            sendReply(bye.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            JoanTrace.note("conf focus retire BYE fail");
        }
    }

    private static JoanSipBuilder.Id idSnapshot() {
        return new JoanSipBuilder.Id(sId.impi, sPublicId, sId.realm,
                sId.localIp, sId.viaPort, sId.contactPort, sId.imei);
    }

    /**
     * INVITE the conference focus without disturbing the two live dialogs:
     * the focus dialog lives in its own Leg until the merge commits.
     */
    private static FocusLeg inviteFocus(String focus) {
        if (!sReg) {
            return null;
        }
        JoanSipBuilder.Id id = idSnapshot();
        JoanSipBuilder.Dialog dlg = new JoanSipBuilder.Dialog();
        String msg = JoanSipBuilder.buildInvite(id, dlg, focus,
                sServiceRoute, sSecVerify, RTP_PORT, sPani, true);
        if (msg == null) {
            return null;
        }
        sInviteAcks.begin(dlg.callId, dlg.cseq, dlg, "", "", focus,
                sServiceRoute);
        InviteWait wait = new InviteWait(dlg.callId, dlg.cseq);
        registerInviteWait(wait);
        Early early = new Early(dlg, wait.cseq, null);
        try {
            send(sSockC, sPcscf, sPcscfPortS,
                    msg.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            clearInviteWait(wait);
            return null;
        }
        long deadline = System.currentTimeMillis() + sInviteTimeoutMs;
        while (System.currentTimeMillis() < deadline) {
            String rx = pollReply(wait, Math.min(400,
                    deadline - System.currentTimeMillis()));
            if (rx == null) {
                continue;
            }
            JoanSipBuilder.Reply p = JoanSipBuilder.parseReply(rx);
            if (p == null) {
                continue;
            }
            if (p.status >= 100 && p.status < 200) {
                if (p.status > 100) {
                    onProvisional(early, id, focus, sServiceRoute,
                            p.status, rx);
                }
                continue;
            }
            if (p.status >= 200 && p.status < 300) {
                sendAck2xx(id, dlg, targetOf(rx, focus), routeOf(rx),
                        nullToEmpty(JoanSipBuilder.header(rx, "To")),
                        nullToEmpty(JoanSipBuilder.header(rx, "From")),
                        wait.cseq);
                FocusLeg fl = new FocusLeg();
                fl.dlg = dlg;
                fl.target = targetOf(rx, focus);
                fl.route = routeOf(rx);
                fl.toHdr = nullToEmpty(JoanSipBuilder.header(rx, "To"));
                fl.fromHdr = nullToEmpty(
                        JoanSipBuilder.header(rx, "From"));
                fl.ourToTag = JoanSipBuilder.tagOf(fl.fromHdr);
                fl.held = false;
                JoanSipBuilder.Media media = JoanSipBuilder.parseSdp(rx);
                if (media == null && early.tag.equals(
                        JoanSipBuilder.extractToTag(rx))) {
                    media = early.media;
                }
                if (media != null) {
                    try {
                        fl.mediaIp = InetAddress.getByName(media.ip);
                        fl.mediaPort = media.port;
                        fl.mediaRtcpPort = media.rtcpPort;
                        fl.mediaPt = media.payloadType;
                        fl.mux = media.mux;
                    } catch (Exception ignored) {
                        fl.mediaIp = null;
                    }
                }
                dlg.remoteTag = JoanSipBuilder.tagOf(fl.toHdr);
                dlg.remoteCseq = 0;
                clearInviteWait(wait);
                return fl;
            }
            sendAckNon2xx(id, dlg, focus, sServiceRoute,
                    nullToEmpty(JoanSipBuilder.header(rx, "To")),
                    nullToEmpty(JoanSipBuilder.header(rx, "From")),
                    wait.cseq, dlg.branch);
            clearInviteWait(wait);
            return null;
        }
        clearInviteWait(wait);
        return null;
    }

    private static String targetOf(String rx, String fallback) {
        String c = JoanSipBuilder.header(rx, "Contact");
        String t = c != null ? JoanSipBuilder.contactUri(c) : fallback;
        if (t != null && t.toLowerCase(java.util.Locale.ROOT)
                .endsWith(";isfocus")) {
            /* The isfocus marker is a Contact parameter naming the focus
             * role; it is not part of the URI requests are sent to. */
            t = t.substring(0, t.length() - ";isfocus".length());
        }
        return t;
    }

    private static String routeOf(String rx) {
        return JoanSipBuilder.routeSet(rx, true, sServiceRoute);
    }

    /** Non-INVITE transaction waiters, keyed cid#cseq. */
    private static final java.util.concurrent.ConcurrentHashMap<String,
            NonInviteWait> sNonInviteWaits =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static final class NonInviteWait {
        final String callId;
        final int cseq;
        final java.util.concurrent.LinkedBlockingQueue<String> replies =
                new java.util.concurrent.LinkedBlockingQueue<>();
        final String method;
        final String branch;
        final String referToUri;
        final String localTag;
        final String remoteTag;
        boolean notifyFinal;
        boolean notifyFailure;
        NonInviteWait(String callId, int cseq, String method,
                      String branch, String referToUri,
                      String localTag, String remoteTag) {
            this.callId = callId;
            this.cseq = cseq;
            this.method = method;
            this.branch = branch;
            this.referToUri = referToUri;
            this.localTag = localTag == null ? "" : localTag;
            this.remoteTag = remoteTag == null ? "" : remoteTag;
        }
    }



    /**
     * REFER one original leg's participant into the focus and confirm the
     * transfer via the implicit subscription (RFC 3515): a 202 is only
     * acceptance; the NOTIFY carrying a final sipfrag is the result.
     */
    private static String referLegIntoFocus(JoanSipBuilder.Id id,
                                            FocusLeg focusLeg, Leg leg,
                                            boolean referSub) {
        /* RFC 3891: Replaces names the replaced dialog by its answerer's
         * tag (to-tag) and initiator's tag (from-tag), as those tags
         * appear in the dialog being replaced. */
        boolean weAnswered = leg.ourToTag != null
                && !leg.ourToTag.isEmpty()
                && leg.ourToTag.equals(leg.dlg.fromTag);
        String remoteTag = toTagOf(leg.toHdr);
        String toTag = weAnswered ? leg.ourToTag : remoteTag;
        String fromTag = weAnswered ? remoteTag : leg.dlg.fromTag;
        if (toTag.isEmpty() || fromTag.isEmpty()) {
            return "NO_TAGS";
        }
        String replaces = leg.dlg.callId
                + ";to-tag=" + toTag
                + ";from-tag=" + fromTag;
        /* RFC 4579 5.10 / RFC 3891: Replaces is a header parameter escaped
         * inside the Refer-To URI. The participant's URI carries the
         * escaped Replaces naming the ORIGINAL dialog to be replaced. */
        String target = leg.target != null && !leg.target.isEmpty()
                ? leg.target : leg.dest;
        String referTo = target + "?Replaces="
                + replaces.replace("%", "%25")
                         .replace(" ", "%20")
                         .replace(";", "%3B")
                         .replace("=", "%3D");
        String refer = JoanSipBuilder.buildReferConf(id, focusLeg.dlg,
                focusLeg.target != null && !focusLeg.target.isEmpty()
                        ? focusLeg.target : focusLeg.dest,
                focusLeg.route, sSecVerify, focusLeg.toHdr,
                focusLeg.fromHdr, referTo, aorOf(id), referSub);
        int referCseq = JoanSipBuilder.cseqForMethod(refer, "REFER");
        String branch = JoanSipBuilder.branchOf(refer);
        NonInviteWait w = new NonInviteWait(focusLeg.dlg.callId,
                referCseq, "REFER", branch, referTo,
                JoanSipBuilder.tagOf(focusLeg.fromHdr),
                JoanSipBuilder.tagOf(focusLeg.toHdr));
        sNonInviteWaits.put(w.callId + "#REFER#" + w.cseq, w);
        try {
            sendReply(refer.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            sNonInviteWaits.remove(w.callId + "#REFER#" + w.cseq, w);
            return "SEND_FAIL";
        }
        try {
            long deadline = System.currentTimeMillis() + 8000;
            boolean accepted = false;
            while (System.currentTimeMillis() < deadline) {
                String rx;
                try {
                    rx = w.replies.poll(400,
                            java.util.concurrent.TimeUnit.MILLISECONDS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
                if (rx == null) {
                    if (w.notifyFinal) {
                        return "CONFIRMED";
                    }
                    if (w.notifyFailure) {
                        return "NOTIFY_FAIL";
                    }
                    continue;
                }
                if (!JoanSipBuilder.requestMethod(rx).isEmpty()) {
                    handleInbound(rx);
                    continue;
                }
                JoanSipBuilder.Reply p = JoanSipBuilder.parseReply(rx);
                if (p == null) {
                    continue;
                }
                if (p.status == 100) {
                    continue;
                }
                if (p.status >= 200 && p.status < 300) {
                    accepted = true;
                    if (!referSub) {
                        return "CONFIRMED";
                    }
                    continue;  /* wait for the NOTIFY final sipfrag */
                }
                if (p.status >= 300) {
                    return "REFUSED " + p.status;
                }
            }
            return accepted ? "ACCEPTED" : "TIMEOUT";
        } finally {
            sNonInviteWaits.remove(w.callId + "#REFER#" + w.cseq, w);
        }
    }

    /**
     * Wait for a non-INVITE final, dispatching NOTIFYs and stray requests
     * through the normal inbound path. Used by SUBSCRIBE etc.
     */
    private static String waitNonInviteFinal(NonInviteWait w,
                                             int timeoutMs) {
        if (w == null) {
            return null;
        }
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            String rx;
            try {
                rx = w.replies.poll(400,
                        java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
            if (rx == null) {
                continue;
            }
            if (!JoanSipBuilder.requestMethod(rx).isEmpty()) {
                handleInbound(rx);
                continue;
            }
            JoanSipBuilder.Reply p = JoanSipBuilder.parseReply(rx);
            if (p == null) {
                continue;
            }
            if (p.status >= 200) {
                return rx;
            }
        }
        return null;
    }

    private static volatile String sConfFocusCallId;
    private static final java.util.List<String> sMergedDialogIds =
            java.util.Collections.synchronizedList(
                    new java.util.ArrayList<String>());

    static String conferenceFocusCallId() {
        return sConfFocusCallId;
    }

    /** Call-IDs of legs that completed transfer into the focus. */
    static String[] mergedDialogIds() {
        synchronized (sMergedDialogIds) {
            String[] out = sMergedDialogIds.toArray(new String[0]);
            sMergedDialogIds.clear();
            return out;
        }
    }

    /** Refer-To target: focus URI with a Replaces parameter naming the leg. */
    private static String focusReferTo(String focusTarget, String callId,
                                       String fromTag, String toTag) {
        String replaces = callId + ";to-tag=" + toTag
                + ";from-tag=" + fromTag;
        String uri = focusTarget;
        boolean hasQ = uri.indexOf('?') >= 0;
        String esc = replaces.replace("%", "%25").replace(" ", "%20");
        /* RFC 3891: Replaces is a header parameter escaped inside the
         * Refer-To URI. A URI that already carries a query gets the
         * escaped header appended with ';', otherwise '?'. */
        return uri + (hasQ ? ";" : "?") + "Replaces=\"" + esc + "\"";
    }

    private static String toTagOf(String toHdr) {
        if (toHdr == null) {
            return "";
        }
        int i = toHdr.indexOf("tag=");
        if (i < 0) {
            return "";
        }
        int v = i + 4;
        int e = v;
        while (e < toHdr.length() && toHdr.charAt(e) != ';'
                && toHdr.charAt(e) != '>' && toHdr.charAt(e) != ' ') {
            e++;
        }
        return toHdr.substring(v, e);
    }

    private static String aorOf(JoanSipBuilder.Id id) {
        return JoanSipBuilder.aorOfPublic(id);
    }

    static String hold(String sipCallId) {
        final String heldCid;
        synchronized (LOCK) {
            if (!sCall || sDlg == null) {
                return "ERR no call";
            }
            if (sipCallId != null && sDlg.callId != null
                    && !sipCallId.equals(sDlg.callId)) {
                if (sParked != null && sParked.dlg != null
                        && sipCallId.equals(sParked.dlg.callId)) {
                    return "OK";
                }
                return "ERR not live";
            }
            if (sLiveHeld) {
                return "OK";
            }
            heldCid = sDlg.callId;
        }
        String r = reInviteLive(true, heldCid);
        if (r != null && r.startsWith("OK")) {
            synchronized (LOCK) {
                /* If the swap already moved on (parked leg resumed), the
                 * held leg is the parked one: leave the live media alone.
                 * Only when this dialog is still live do we own media. */
                if (sDlg != null && sDlg.callId != null
                        && sDlg.callId.equals(heldCid)) {
                    JoanMedia.stop();
                    sLiveHeld = true;
                }
            }
            JoanTrace.note("app hold cid=" + heldCid);
        } else {
            synchronized (LOCK) {
                /* If the failed hold belongs to the now-parked leg, its
                 * snapshot says held=true (snapLocked is optimistic); put
                 * the truth back so a later resume holds it properly. */
                if (sParked != null && sParked.dlg != null
                        && heldCid != null
                        && heldCid.equals(sParked.dlg.callId)) {
                    sParked.held = false;
                }
            }
            JoanTrace.note("app hold FAIL cid=" + heldCid + " " + r);
        }
        return r;
    }

    static String resume(String sipCallId) {
        boolean swap;
        synchronized (LOCK) {
            if (!sCall || sDlg == null) {
                return "ERR no call";
            }
            swap = sipCallId != null && sParked != null && sParked.dlg != null
                    && sipCallId.equals(sParked.dlg.callId);
            if (!swap && sipCallId != null && sDlg.callId != null
                    && !sipCallId.equals(sDlg.callId)) {
                return "ERR not live";
            }
        }
        if (swap) {
            String live = currentCallId();
            String h = hold(live); // awaits confirmed success, including a duplicate hold
            if (h == null || !h.startsWith("OK")) return h;
            synchronized (LOCK) {
                if (!sCall || sParked == null || sParked.dlg == null
                        || !sipCallId.equals(sParked.dlg.callId)
                        || !live.equals(currentCallId()) || !sLiveHeld) {
                    return "ERR dialogs changed during swap";
                }
                Leg was = snapLocked();
                loadLocked(sParked);
                sParked = was;
            }
        }
        String r = reInviteLive(false, sipCallId);
        if ("INFLIGHT".equals(r)) {
            /* A transaction on the same dialog is still pending; refuse
             * rather than race it. The framework can retry resume. */
            JoanTrace.note("app resume refused (in flight)");
            return "ERR reinvite in flight";
        }
        if (r != null && r.startsWith("OK")) {
            sLiveHeld = false;
            JoanTrace.note("app resume");
        }
        return r;
    }

    private static Leg snapLocked() {
        Leg l = new Leg();
        l.dlg = sDlg;
        l.dest = sDest;
        l.target = sTarget;
        l.route = sRoute;
        l.toHdr = sToHdr;
        l.fromHdr = sFromHdr;
        l.ourToTag = sOurToTag;
        l.mediaIp = sMediaIp;
        l.mediaPort = sMediaPort;
        l.mediaRtcpPort = sMediaRtcpPort;
        l.mediaPt = sMediaPt;
        l.mediaAmrWb = sMediaAmrWb;
        l.mediaAmrBitrate = sMediaAmrBitrate;
        l.mediaAmrOct = sMediaAmrOct;
        l.mediaAmrMaxMode = sMediaAmrMaxMode;
        l.mediaTePt = sMediaTePt;
        l.mux = sMediaMux;
        l.held = sLiveHeld;
        return l;
    }

    private static void loadLocked(Leg l) {
        sDlg = l.dlg;
        sDest = l.dest;
        sTarget = l.target;
        sRoute = l.route;
        sToHdr = l.toHdr;
        sFromHdr = l.fromHdr;
        sOurToTag = l.ourToTag;
        sMediaIp = l.mediaIp;
        sMediaPort = l.mediaPort;
        sMediaRtcpPort = l.mediaRtcpPort;
        sMediaPt = l.mediaPt;
        sMediaAmrWb = l.mediaAmrWb;
        sMediaAmrBitrate = l.mediaAmrBitrate;
        sMediaAmrOct = l.mediaAmrOct;
        sMediaAmrMaxMode = l.mediaAmrMaxMode;
        sMediaTePt = l.mediaTePt;
        sMediaMux = l.mux;
        sLiveHeld = l.held;
    }

    private static String reInviteLive(boolean held) {
        return reInviteLive(held, null);
    }

    /**
     * re-INVITE a specific leg (live or parked). With the optimistic swap
     * hold the framework can move the live/parked bookkeeping while our
     * hold thread is still starting up; targeting by Call-ID means the
     * hold lands on the leg it was asked for, not whichever leg happens
     * to be live when we finally read the dialog state.
     */
    private static String reInviteLive(boolean held, String forCallId) {
        JoanSipBuilder.Dialog dlg;
        String target, route, toHdr, fromHdr;
        synchronized (LOCK) {
            if (sId == null) {
                return "ERR no dialog";
            }
            if (forCallId != null && sParked != null && sParked.dlg != null
                    && forCallId.equals(sParked.dlg.callId)) {
                dlg = sParked.dlg;
                target = sParked.target != null && !sParked.target.isEmpty()
                        ? sParked.target : sParked.dest;
                route = sParked.route;
                toHdr = sParked.toHdr;
                fromHdr = sParked.fromHdr;
            } else {
                if (sDlg == null) {
                    return "ERR no dialog";
                }
                if (forCallId != null && sDlg.callId != null
                        && !forCallId.equals(sDlg.callId)) {
                    return "ERR leg not found";
                }
                dlg = sDlg;
                target = sTarget != null && !sTarget.isEmpty()
                        ? sTarget : sDest;
                route = sRoute;
                toHdr = sToHdr;
                fromHdr = sFromHdr;
            }
        }
        if (target == null || target.isEmpty()) {
            return "ERR no target";
        }
        InviteFlight claim = new InviteFlight(held);
        InviteFlight owner = sInviteFlights.putIfAbsent(dlg.callId, claim);
        if (owner != null) {
            // A repeated hold may join that SAME hold, never an outstanding resume.
            if (!held || !owner.held) return "INFLIGHT";
            try { return owner.result.get(30, java.util.concurrent.TimeUnit.SECONDS); }
            catch (Exception e) { return "ERR pending hold failed"; }
        }
        String result = "ERR reinvite aborted";
        try {
            JoanSipBuilder.Id id;
            String inv;
            synchronized (LOCK) {
                if (sId == null || !sReg || !dialogAlive(dlg.callId)) {
                    return "ERR dialog ended";
                }
                id = new JoanSipBuilder.Id(sId.impi, sPublicId,
                        sId.realm, sId.localIp, sId.viaPort, sId.contactPort, sId.imei);
                String sdp = JoanSipBuilder.sdpHold(id.localIp, RTP_PORT, held);
                if (JoanSipBuilder.holdSdp() != 0) {
                    boolean live = dlg == sDlg;
                    int pt = live ? sMediaPt
                            : sParked != null && sParked.dlg == dlg
                                    ? sParked.mediaPt : -1;
                    int tePt = live ? sMediaTePt
                            : sParked != null && sParked.dlg == dlg
                                    ? sParked.mediaTePt : 0;
                    boolean mux = live ? sMediaMux
                            : sParked != null && sParked.dlg == dlg
                                    && sParked.mux;
                    if (dlg.sdpSess > 0) {
                        dlg.sdpVer++;
                    }
                    sdp = JoanSipBuilder.reoffer(sdp, dlg.sdpSess, dlg.sdpVer,
                            pt > 0 ? pt : -1, tePt, mux);
                    JoanTrace.note("app reinvite offer pt=" + pt + " te_pt="
                            + tePt + " mux=" + mux + " sdp_ver=" + dlg.sdpVer
                            + " same_sess=" + (dlg.sdpSess > 0));
                }
                inv = JoanSipBuilder.buildReInvite(id, dlg, target, route,
                        sSecVerify, toHdr, fromHdr, sdp);
            }
            result = driveReinvite(id, inv, dlg, target, route, toHdr, fromHdr, held);
            return result;
        } finally {
            claim.result.complete(result);
            sInviteFlights.remove(dlg.callId, claim);
        }
    }

    private static String driveReinvite(JoanSipBuilder.Id id, String inv,
                                        JoanSipBuilder.Dialog dlg,
                                        String target, String route,
                                        String toHdr, String fromHdr,
                                        boolean held) {
        int inviteCseq = dlg.cseq;
        String inviteBranch = dlg.branch;
        sInviteAcks.begin(dlg.callId, inviteCseq, dlg, toHdr, fromHdr,
                target, route);
        InviteWait wait = new InviteWait(dlg.callId, inviteCseq);
        registerInviteWait(wait);
        JoanTrace.note("app reinvite send held=" + held
                + " cseq=" + inviteCseq + " cid=" + dlg.callId);
        try {
            try {
                sendReply(inv.getBytes(StandardCharsets.US_ASCII));
            } catch (Exception e) {
                JoanTrace.note("app reinvite ERR send");
                return "ERR reinvite send";
            }
            return awaitReinviteFinal(id, dlg, target, route, toHdr,
                    fromHdr, held, wait, inviteCseq, inviteBranch);
        } finally {
            clearInviteWait(wait);
        }
    }

    private static String awaitReinviteFinal(JoanSipBuilder.Id id,
                                             JoanSipBuilder.Dialog dlg,
                                             String target, String route,
                                             String toHdr, String fromHdr,
                                             boolean held, InviteWait wait,
                                             int inviteCseq,
                                             String inviteBranch) {
        long deadline = System.currentTimeMillis() + 25000;
        while (sReg && dialogAlive(dlg.callId) && System.currentTimeMillis() < deadline) {
            String rx = pollReply(wait, Math.min(400, deadline - System.currentTimeMillis()));
            if (rx == null) continue;
            JoanSipBuilder.Reply p = JoanSipBuilder.parseReply(rx);
            if (p == null || p.status < 200) continue;
            if (p.status < 300) {
                String contact = JoanSipBuilder.header(rx, "Contact");
                if (contact != null) target = JoanSipBuilder.contactUri(contact);
                if (!sendAck2xx(id, dlg, target, route, toHdr, fromHdr, inviteCseq))
                    return "ERR reinvite ack send";
                return "OK";
            }
            sendAckNon2xx(id, dlg, target, route, toHdr, fromHdr, inviteCseq, inviteBranch);
            JoanTrace.note("app reinvite ERR " + p.status);
            if (p.status == 481) {
                endDeadDialog(dlg.callId);
            }
            return "ERR reinvite " + p.status;
        }
        JoanTrace.note("app reinvite ERR timeout or ended");
        return "ERR reinvite timeout or ended";
    }

    private static void startListen() {
        if (sListen != null && sListen.isAlive()) {
            return;
        }
        sListen = new Thread(JoanSipUa::listenLoop, "joan-sip-ua");
        sListen.setDaemon(true);
        sListen.start();
    }

    private static void listenLoop() {
        while (sReg && sListen == Thread.currentThread()) {
            try {
                pollOld();
                probeIfSilent();
                String rx = pollTcp();
                if (rx == null) {
                    rx = recvEither(80);
                }
                if (rx == null) {
                    continue;
                }
                handleInbound(rx);
            } catch (Throwable t) {
                JoanTrace.note("listen " + t.getClass().getSimpleName());
            }
        }
    }

    private static boolean sendAck2xx(JoanSipBuilder.Id id,
                                      JoanSipBuilder.Dialog dlg,
                                      String target, String route,
                                      String toHdr, String fromHdr,
                                      int inviteCseq) {
        try {
            String ack = JoanSipBuilder.buildAck2xx(id, dlg, target, route,
                    sSecVerify, toHdr, fromHdr, inviteCseq);
            sInviteAcks.remember2xx(dlg.callId, inviteCseq, ack);
            sendReply(ack.getBytes(StandardCharsets.US_ASCII));
            return true;
        } catch (Exception e) {
            JoanTrace.note("ACK 2xx send " + e.getClass().getSimpleName());
            return false;
        }
    }

    private static boolean sendAckNon2xx(JoanSipBuilder.Id id,
                                         JoanSipBuilder.Dialog dlg,
                                         String target, String route,
                                         String toHdr, String fromHdr,
                                         int inviteCseq, String inviteBranch) {
        try {
            String ack = JoanSipBuilder.buildAckNon2xx(id, dlg, target, route,
                    sSecVerify, toHdr, fromHdr, inviteCseq, inviteBranch);
            if (ack == null) {
                return false;
            }
            sInviteAcks.rememberNon2xx(dlg.callId, inviteCseq, ack);
            sendReply(ack.getBytes(StandardCharsets.US_ASCII));
            return true;
        } catch (Exception e) {
            JoanTrace.note("ACK non2xx send " + e.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * Re-send the exact archived ACK for a repeated final response. Never
     * reconstruct it from a mutable dialog: a newer hold/resume may already
     * have changed that dialog's CSeq and latest INVITE branch.
     */
    private static boolean reAckFinal(String callId, int inviteCseq,
                                      int status) {
        if (status < 200 || inviteCseq <= 0) {
            /* Non-INVITE finals (e.g. a BYE 200 parses to cseq=-1) are
             * not INVITE transactions; nothing to re-ACK, and logging
             * them as archive misses is noise. */
            return false;
        }
        String ack = status < 300
                ? sInviteAcks.ack2xx(callId, inviteCseq)
                : sInviteAcks.ackNon2xx(callId, inviteCseq);
        if (ack == null) {
            JoanTrace.note("ACK archive miss status=" + status
                    + " cseq=" + inviteCseq + " cid=" + callId);
            return false;
        }
        try {
            sendReply(ack.getBytes(StandardCharsets.US_ASCII));
            JoanTrace.note("re-ACK final status=" + status
                    + " cseq=" + inviteCseq + " cid=" + callId);
            return true;
        } catch (Exception e) {
            JoanTrace.note("re-ACK send " + e.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * A final this transaction's loop does not own: hand it to another
     * active waiter (a concurrent optimistic swap transaction) if one
     * exists, otherwise ACK it from the send-time snapshot so the
     * retransmission storm dies at the source.
     */
    private static void routeOrAckLate(String callId, int cseq, int status,
                                       String rx) {
        InviteWait other = sInviteWaits.get(callId + "#" + cseq);
        if (other != null) {
            JoanTrace.note("reply cross-routed status=" + status
                    + " cseq=" + cseq + " cid=" + callId);
            other.replies.offer(rx);
            return;
        }
        ackLateFinal(callId, cseq, status, rx);
    }

    /**
     * A final response for an INVITE WE SENT, arriving after its waiting
     * transaction already gave up (slow SBC chains answer in 15+ s). ACK it
     * from the send-time snapshot so the far end stops retransmitting the
     * final — an unACKed 200 storm is what wedges the network for every
     * later re-INVITE. Truly unknown transactions are still never ACKed.
     */
    private static boolean ackLateFinal(String callId, int inviteCseq,
                                        int status, String rx) {
        if (status < 200 || inviteCseq <= 0) {
            return false;
        }
        String ack = status < 300
                ? sInviteAcks.ackLate2xx(sId, callId, inviteCseq, sSecVerify,
                        rx)
                : sInviteAcks.ackLateNon2xx(sId, callId, inviteCseq,
                        sSecVerify, rx);
        if (ack == null) {
            return false;
        }
        try {
            sendReply(ack.getBytes(StandardCharsets.US_ASCII));
            JoanTrace.note("late ACK final status=" + status
                    + " cseq=" + inviteCseq + " cid=" + callId);
            return true;
        } catch (Exception e) {
            JoanTrace.note("late ACK send " + e.getClass().getSimpleName());
            return false;
        }
    }


    /**
     * An UPDATE on a call that is still being set up. The network uses it
     * to move the early audio, say from an announcement to ringback; the
     * dialog is not in sDlg yet, so the established path would answer 481.
     */
    private static void answerEarlyUpdate(Early e, String rx) {
        JoanSipBuilder.Media o = JoanSipBuilder.parseSdp(rx);
        JoanSipBuilder.Codec c = o == null ? null
                : JoanSipBuilder.selectAnswerCodec(o);
        String sdp = o == null ? null : JoanSipBuilder.sdpAnswer(
                sId.localIp, RTP_PORT, o, c);
        JoanTrace.note("app inbound UPDATE dialog=early sdp="
                + (o == null ? "no" : "yes"));
        try {
            sendReply(buildResponse(rx, 200, "OK", sId, e.dlg.fromTag, sdp,
                    null).getBytes(StandardCharsets.US_ASCII));
        } catch (Exception ex) {
            return;     // the network repeats it
        }
        if (o != null) {
            o.payloadType = c == null ? 0 : c.pt;
            o.codecName = c == null ? "" : c.name;
            e.codec = c;
            e.media = o;
            e.updated = true;
        }
    }

    private static void handleInbound(String rx) {
        String method = JoanSipBuilder.requestMethod(rx);
        if (!method.isEmpty() && !"INVITE".equals(method)
                && !"ACK".equals(method) && !"BYE".equals(method)
                && !"CANCEL".equals(method)) {
            /* Non-INVITE finals for REFER/SUBSCRIBE route to their owning
             * transaction waiters; NOTIFYs update refer subscriptions and
             * are answered. Anything else falls through to the existing
             * per-method handlers below. */
            String cid = JoanSipBuilder.header(rx, "Call-ID");
            int cseq = JoanSipBuilder.cseqForMethod(rx, method);
            String branch = JoanSipBuilder.branchOf(rx);
            /* The two sides count CSeq separately, so a request that
             * shares a number with one of ours is still a request. */
            if ("NOTIFY".equals(method)) {
                String event = JoanSipBuilder.header(rx, "Event");
                String subState = JoanSipBuilder.header(rx,
                        "Subscription-State");
                String body = JoanSipBuilder.bodyOf(rx);
                int sipfragStatus = sipfragFinalStatus(body);
                for (NonInviteWait w : sNonInviteWaits.values()) {
                    if (!w.callId.equals(cid)) {
                        continue;
                    }
                    if (!"REFER".equals(w.method)) {
                        continue;
                    }
                    String id = referEventId(event);
                    if (id == null || Integer.parseInt(id) != w.cseq) {
                        continue;
                    }
                    String notifyTo = JoanSipBuilder.tagOf(
                            JoanSipBuilder.header(rx, "To"));
                    String notifyFrom = JoanSipBuilder.tagOf(
                            JoanSipBuilder.header(rx, "From"));
                    if (w.localTag.isEmpty() || w.remoteTag.isEmpty()
                            || !w.localTag.equals(notifyTo)
                            || !w.remoteTag.equals(notifyFrom)) {
                        JoanTrace.note("app REFER NOTIFY ignored: dialog mismatch");
                        continue;
                    }
                    /* Answer the NOTIFY so the notifier stops retrying. */
                    try {
                        sendReply(buildResponse(rx, 200, "OK", sId,
                                JoanSipBuilder.tagOf(h_of(rx)), null)
                                .getBytes(StandardCharsets.US_ASCII));
                    } catch (Exception ignored) {
                        // ignore
                    }
                    if (sipfragStatus > 0 && subState != null
                            && subState.toLowerCase(
                            java.util.Locale.ROOT).startsWith("terminated")) {
                        w.notifyFinal = sipfragStatus < 300;
                        w.notifyFailure = sipfragStatus >= 300;
                    }
                    return;
                }
                /* Conference event package NOTIFYs keep their existing
                 * handler below. */
            }
        }
        if (method.isEmpty()) {
            JoanSipBuilder.Reply p = JoanSipBuilder.parseReply(rx);
            if (p == null) {
                return;
            }
            String cid = JoanSipBuilder.header(rx, "Call-ID");
            int cseq = JoanSipBuilder.cseqForMethod(rx, "INVITE");
            /* An already-completed transaction wins over an active waiter:
             * this is a retransmitted older final, not a reply to the newer
             * hold/resume that happens to share the dialog Call-ID. A late
             * first final for a known INVITE is ACKed from its snapshot so
             * the retransmission storm dies instead of wedging the SBC. */
            if (p.status >= 200 && reAckFinal(cid, cseq, p.status)) {
                return;
            }
            String cseqHdr = JoanSipBuilder.header(rx, "CSeq");
            if (cseqHdr != null) {
                int sp = cseqHdr.lastIndexOf(' ');
                if (sp > 0) {
                    String replyMethod = cseqHdr.substring(sp + 1).trim();
                    if (!"INVITE".equals(replyMethod) && !"REGISTER"
                            .equals(replyMethod)) {
                        try {
                            int n = Integer.parseInt(
                                    cseqHdr.substring(0, sp).trim());
                            NonInviteWait nw = sNonInviteWaits.get(
                                    cid + "#" + replyMethod + "#" + n);
                            if (nw != null) {
                                nw.replies.offer(rx);
                                return;
                            }
                            if ("PRACK".equals(replyMethod)) {
                                JoanTrace.note("app PRACK reply=" + p.status);
                                return;
                            }
                        } catch (NumberFormatException ignored) {
                            // fall through to INVITE handling
                        }
                    }
                }
            }
            InviteWait w = sInviteWaits.get(cid + "#" + cseq);
            if (w != null && w.matches(cid, cseq)) {
                JoanTrace.note("reply routed status=" + p.status
                        + " cseq=" + cseq + " via="
                        + (sReplyTcp ? "tcp" : "udp"));
                w.replies.offer(rx);
                return;
            }
            // A send-time snapshot is not a completed transaction. The
            // first final belongs to its waiter (pjsip sip_inv.c late ACK
            // guard); only a final without an active owner takes this path.
            if (p.status >= 200 && ackLateFinal(cid, cseq, p.status, rx)) {
                return;
            }
            if (p.status >= 200 && cseq > 0) {
                /* Do not manufacture an ACK for a transaction we never
                 * sent (unknown Call-ID/CSeq pair). Known-but-late finals
                 * were handled above from their send-time snapshot.
                 * cseq<=0 finals (e.g. BYE 200s) are not INVITE
                 * transactions at all and are silently ignored. */
                JoanTrace.note("unmatched final status=" + p.status
                        + " cseq=" + cseq + " cid=" + cid);
            }
            return;
        }
        if ("BYE".equals(method)) {
            String cid = JoanSipBuilder.header(rx, "Call-ID");
            String remoteTag = JoanSipBuilder.tagOf(
                    JoanSipBuilder.header(rx, "From"));
            String localTag = JoanSipBuilder.tagOf(
                    JoanSipBuilder.header(rx, "To"));
            JoanTrace.note("app inbound BYE");
            synchronized (LOCK) {
                if (sParked != null && sParked.dlg != null
                        && cid != null && cid.equals(sParked.dlg.callId)
                        && !remoteTag.isEmpty()
                        && remoteTag.equals(JoanSipBuilder.tagOf(sParked.toHdr))
                        && !localTag.isEmpty()
                        && localTag.equals(sParked.ourToTag)) {
                    String tag = sParked.ourToTag != null
                            ? sParked.ourToTag : "x";
                    sParked = null;
                    try {
                        sendReply(buildResponse(rx, 200, "OK", sId, tag, null)
                                .getBytes(StandardCharsets.US_ASCII));
                    } catch (Exception ignored) {
                        // ignore
                    }
                    JoanMmTelFeature.onDialogEnded(cid);
                    return;
                }
                boolean liveMatch = sCall && sDlg != null && cid != null
                        && cid.equals(sDlg.callId)
                        && !remoteTag.isEmpty()
                        && remoteTag.equals(JoanSipBuilder.tagOf(sToHdr))
                        && !localTag.isEmpty()
                        && (localTag.equals(sOurToTag)
                        || localTag.equals(JoanSipBuilder.tagOf(sFromHdr)));
                if (!liveMatch) {
                    /* A BYE that names no dialog we own must not tear down
                     * whichever call happens to be live. RFC 3261 15.1.2:
                     * answer 481 and leave every call alone. */
                    try {
                        sendReply(buildResponse(rx, 481,
                                "Call/Transaction Does Not Exist", sId,
                                "stale", null)
                                .getBytes(StandardCharsets.US_ASCII));
                    } catch (Exception ignored) {
                        // ignore
                    }
                    JoanTrace.note("app BYE for unknown dialog ignored");
                    return;
                }
            }
            try {
                sendReply(buildResponse(rx, 200, "OK", sId,
                        sOurToTag != null ? sOurToTag : "x", null)
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (Exception ignored) {
                // ignore
            }
            synchronized (LOCK) {
                clearLiveLocked("remote BYE");
            }
            if (cid != null) {
                JoanMmTelFeature.onDialogEnded(cid);
            } else {
                JoanMmTelFeature.onCallEndedRemotely();
            }
            return;
        }
        if ("CANCEL".equals(method)) {
            handleCancel(rx);
            return;
        }
        if ("UPDATE".equals(method)) {
            /* RFC 4028 session refresh, and RFC 3311 more generally. The
             * network is asking whether the session is still wanted; the
             * answer is a 200 with our media, not silence. Unanswered, the
             * refresh fails and the call is torn down -- the one way a
             * healthy long call dies for a protocol reason.
             *
             * An UPDATE that names no dialog we own gets 481 rather than
             * an answer that would confirm a session we are not in. */
            String cid = JoanSipBuilder.header(rx, "Call-ID");
            String se = JoanSipBuilder.header(rx, "Session-Expires");
            Early e = sEarly;
            if (e != null && cid != null && cid.equals(e.dlg.callId)) {
                answerEarlyUpdate(e, rx);
                return;
            }
            synchronized (LOCK) {
                boolean mine = sCall && sDlg != null && cid != null
                        && cid.equals(sDlg.callId);
                String tag = sOurToTag != null && !sOurToTag.isEmpty()
                        ? sOurToTag : "x";
                JoanTrace.note("app inbound UPDATE dialog=" + (mine ? "ours" : "unknown")
                        + (se == null ? "" : " session-expires=\"" + se.trim() + "\""));
                if (!mine) {
                    try {
                        sendReply(buildResponse(rx, 481,
                                "Call/Transaction Does Not Exist", sId, tag, null)
                                .getBytes(StandardCharsets.US_ASCII));
                    } catch (Exception ignored) {
                        // ignore
                    }
                    return;
                }
                /* If it carries an offer, answer with the codec already
                 * negotiated rather than renegotiating mid-call. */
                String sdp = null;
                if (JoanSipBuilder.parseSdp(rx) != null) {
                    JoanSipBuilder.Media o = JoanSipBuilder.parseSdp(rx);
                    sdp = JoanSipBuilder.sdpAnswer(sId.localIp, RTP_PORT, o,
                            JoanSipBuilder.selectAnswerCodec(o));
                }
                /* This UPDATE is the peer's session refresh. Echoing the
                 * interval back is what confirms the session for another
                 * one; answering 200 with no Session-Expires leaves the
                 * peer's own timer running out and the call dropped from
                 * the far side for a reason nothing here would explain. */
                String seOut = sessionTimerOnInboundRefresh(rx, "UPDATE");
                try {
                    sendReply(buildResponse(rx, 200, "OK", sId, tag, sdp,
                            seOut.isEmpty() ? null : seOut)
                            .getBytes(StandardCharsets.US_ASCII));
                } catch (Exception ignored) {
                    // ignore
                }
            }
            return;
        }
        if ("OPTIONS".equals(method)) {
            /* Cores use OPTIONS as a liveness probe. Silence can get the
             * binding torn down, and we advertise OPTIONS in Allow, so
             * answer it and say what we accept. */
            try {
                sendReply(buildResponse(rx, 200, "OK", sId,
                        sOurToTag != null ? sOurToTag : "opt", null,
                        "Allow: " + JoanSipBuilder.ALLOW + "\r\n")
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (Exception ignored) {
                // ignore
            }
            return;
        }
        if ("NOTIFY".equals(method)) {
            /* Conference event package NOTIFYs (and any dialog-scoped
             * NOTIFY): always answer 200 so the notifier does not retry,
             * and hand the body to the conference-info parser when it
             * is the conference package. */
            String event = JoanSipBuilder.header(rx, "Event");
            try {
                sendReply(buildResponse(rx, 200, "OK", sId,
                        sOurToTag != null ? sOurToTag : "ntf", null)
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (Exception ignored) {
                // ignore
            }
            if (event != null && event.toLowerCase(
                    java.util.Locale.ROOT).startsWith("conference")) {
                java.util.List<String> users =
                        JoanSipBuilder.parseConferenceUsers(rx);
                if (users != null) {
                    JoanTrace.note("conf-info users=" + users.size());
                    JoanMmTelFeature.onConferenceUsers(users);
                }
            } else if (event != null && event.toLowerCase(
                    java.util.Locale.ROOT).startsWith("reg")) {
                handleRegEventNotify(rx);
            }
            return;
        }
        if ("REFER".equals(method)) {
            /* We are the referee of a transfer (e.g. the network asking
             * us to join a conference). Answering 202 is allowed when we
             * take no automatic action; the user decides. */
            /* We are not a working referee: a 202 would create an implicit
             * refer subscription we never drive (RFC 3515). Decline until
             * inbound transfer support exists. */
            try {
                sendReply(buildResponse(rx, 603, "Decline", sId,
                        sOurToTag != null ? sOurToTag : "ref", null)
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (Exception ignored) {
                // ignore
            }
            JoanTrace.note("app inbound REFER (answered 603)");
            return;
        }
        if (!"INVITE".equals(method)) {
            /* Log the method, never the message: where the REGISTER
             * Contact advertises +g.3gpp.smsip the core delivers SMS here
             * as a SIP MESSAGE, and its body is the text of someone's SMS. */
            if ("MESSAGE".equals(method) && JoanSms.enabled()) {
                handleSmsMessage(rx);
                return;
            }
            if ("PRACK".equals(method)) {
                /* A PRACK only acknowledges a reliable provisional, and
                 * RFC 3262 s3 wants a 200 for it. We never send a 1xx
                 * with Require: 100rel, so this should not arrive -- but
                 * PRACK is in our Allow, and answering 501 to a method we
                 * advertise is the kind of contradiction that makes a
                 * core give up on the dialog. */
                try {
                    sendReply(buildResponse(rx, 200, "OK", sId,
                            sOurToTag != null ? sOurToTag : "prk", null)
                            .getBytes(StandardCharsets.US_ASCII));
                    JoanTrace.note("app inbound PRACK; 200");
                } catch (Exception ignored) {
                    // the sender retransmits
                }
                return;
            }
            if (!"ACK".equals(method)) {
                /* ACK needs no response and ignoring it is correct.
                 * Everything else does: RFC 3261 8.2.1 requires a UAS to
                 * answer a request it cannot handle, and dropping one
                 * silently makes the sender retransmit and then tear the
                 * dialog down. An unanswered in-dialog UPDATE is exactly
                 * how a session refresh becomes a dropped call. */
                JoanTrace.note("app inbound unhandled method=" + method
                        + "; answered 501");
                try {
                    sendReply(buildResponse(rx, 501, "Not Implemented", sId,
                            null, null).getBytes(StandardCharsets.US_ASCII));
                } catch (Exception ignored) {
                    // nothing further to try
                }
            }
            return;
        }
        /* INVITE from here on. */
        String invCid = JoanSipBuilder.header(rx, "Call-ID");
        int invCseq = JoanSipBuilder.cseqForMethod(rx, "INVITE");
        String heldNow = sHeldInvite;
        if (heldNow != null && invCid != null
                && invCid.equals(JoanSipBuilder.header(heldNow, "Call-ID"))) {
            /* Retransmitted initial INVITE while we still ring: resend the
             * provisionals, never a 486 (the voicemail bug). */
            String tag = sRingingToTag != null ? sRingingToTag : "ring";
            try {
                sendReply(buildResponse(rx, 100, "Trying", sId, null, null)
                        .getBytes(StandardCharsets.US_ASCII));
                sendReply(buildResponse(rx, 180, "Ringing", sId, tag, null)
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (Exception ignored) {
                // ignore
            }
            JoanTrace.note("app inbound INVITE retransmit; 180 resent");
            return;
        }
        if (sCall && sDlg != null && invCid != null
                && invCid.equals(sDlg.callId)) {
            /* Same dialog as the live call: either a retransmission of the
             * answered INVITE or an in-dialog re-INVITE (remote hold etc.).
             * Neither is a new call. Local CSeq is never the remote space. */
            String remoteTag = JoanSipBuilder.tagOf(
                    JoanSipBuilder.header(rx, "From"));
            String localTag = JoanSipBuilder.tagOf(
                    JoanSipBuilder.header(rx, "To"));
            boolean tagsMatch = !remoteTag.isEmpty()
                    && remoteTag.equals(sDlg.remoteTag != null
                    && !sDlg.remoteTag.isEmpty()
                    ? sDlg.remoteTag : JoanSipBuilder.tagOf(sToHdr))
                    && (localTag.isEmpty()
                    || localTag.equals(sOurToTag)
                    || localTag.equals(JoanSipBuilder.tagOf(sFromHdr)));
            if (invCseq > 0 && invCseq == sDlg.remoteCseq && tagsMatch) {
                String cached = sInvite200;
                try {
                    if (cached != null && !cached.isEmpty()) {
                        sendReply(cached.getBytes(StandardCharsets.US_ASCII));
                    } else {
                        String tag = sOurToTag != null ? sOurToTag : "dlg";
                        sendReply(buildResponse(rx, 200, "OK", sId, tag, null)
                                .getBytes(StandardCharsets.US_ASCII));
                    }
                } catch (Exception ignored) {
                    // ignore
                }
                JoanTrace.note("app inbound INVITE retransmit; 200 resent");
                return;
            }
            if (!tagsMatch) {
                try {
                    sendReply(buildResponse(rx, 481,
                            "Call/Transaction Does Not Exist", sId,
                            "stale", null)
                            .getBytes(StandardCharsets.US_ASCII));
                } catch (Exception ignored) {
                    // ignore
                }
                JoanTrace.note("app inbound INVITE dialog-tag mismatch; 481");
                return;
            }
            if (inFlightOn(invCid)) {
                /* Glare with our own outstanding re-INVITE: RFC 3261 14.1
                 * says 491, not a silent drop and not a second call. */
                try {
                    sendReply(buildResponse(rx, 491, "Request Pending",
                            sId, sOurToTag, null)
                            .getBytes(StandardCharsets.US_ASCII));
                } catch (Exception ignored) {
                    // ignore
                }
                JoanTrace.note("app inbound re-INVITE glare; 491");
                return;
            }
            /* A re-INVITE carrying Session-Expires is the peer's session
             * refresh, not a media change. RFC 4028 lets either method
             * carry it, and a carrier configured for
             * SESSION_REFRESH_METHOD_INVITE will only ever use this one.
             * Declining it 488 answers the refresh with a failure, and
             * the peer then tears the call down when its own timer runs
             * out -- a long call dying for a protocol reason, which is
             * the exact failure session timers exist to prevent. */
            /* A direction change is the peer holding or resuming us.
             * RFC 3264 s8.4 makes this an ordinary re-INVITE, and it is
             * the one the far end sends when its user presses hold.
             * Declining it 488 refuses a request the peer is entitled to
             * make, and cores differ on whether that ends the call --
             * some drop it, which is a user pressing hold and losing the
             * call. Answer it, mirror the direction, and stop sending
             * RTP into a stream nobody is listening to. */
            JoanSipBuilder.Media reOffer = JoanSipBuilder.parseSdp(rx);
            if (reOffer != null && reInviteKeepsNegotiatedMedia(rx)
                    && !JoanSipBuilder.DIR_SENDRECV.equals(reOffer.direction)
                            != sLiveHeld) {
                handlePeerDirectionChange(rx, reOffer);
                return;
            }
            String refreshSe = JoanSipBuilder.header(rx, "Session-Expires");
            if (refreshSe != null
                    && JoanSessionTimer.parseExpires(refreshSe) > 0
                    && reInviteKeepsNegotiatedMedia(rx)) {
                String seOut = sessionTimerOnInboundRefresh(rx, "re-INVITE");
                String sdpOut = null;
                JoanSipBuilder.Media o = JoanSipBuilder.parseSdp(rx);
                if (o != null) {
                    sdpOut = JoanSipBuilder.sdpAnswer(sId.localIp, RTP_PORT,
                            o, JoanSipBuilder.selectAnswerCodec(o));
                }
                try {
                    sendReply(buildResponse(rx, 200, "OK", sId, sOurToTag,
                            sdpOut, seOut.isEmpty() ? null : seOut)
                            .getBytes(StandardCharsets.US_ASCII));
                    JoanTrace.note("app inbound re-INVITE session refresh; 200");
                } catch (Exception ignored) {
                    // the peer retransmits; nothing to do here
                }
                return;
            }
            /* In-dialog re-INVITE with a new offer: not implemented. Say so
             * honestly instead of ringing a second call. */
            try {
                sendReply(buildResponse(rx, 488, "Not Acceptable Here",
                        sId, sOurToTag, null,
                        "Reason: SIP;cause=488;text=\"re-INVITE unsupported\"")
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (Exception ignored) {
                // ignore
            }
            JoanTrace.note("app inbound in-dialog re-INVITE declined 488");
            return;
        }
        if (sHeldInvite != null) {
            try {
                sendReply(buildResponse(rx, 486, "Busy Here", sId,
                        "busy", null)
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (Exception ignored) {
                // ignore
            }
            JoanTrace.note("app inbound INVITE busy; ringing already held");
            return;
        }
        JoanSipBuilder.Media offer = JoanSipBuilder.parseSdp(rx);
        if (offer != null && JoanSipBuilder.selectAnswerCodec(offer) == null) {
            /* Nothing in the offer we can carry. Better to decline than to
             * ring the user for a call that cannot have audio. This used
             * to fire whenever PCMU was absent, because the answer was
             * PCMU regardless of the offer; it now fires only when AMR-WB,
             * AMR and PCMU are all absent or unusable. */
            JoanTrace.note("app inbound INVITE: no usable codec; 488");
            try {
                sendReply(buildResponse(rx, 488, "Not Acceptable Here",
                        sId, "nocodec", null)
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (Exception ignored) {
                // ignore
            }
            return;
        }
        sRingingToTag = String.format("%012x",
                new java.security.SecureRandom().nextLong() & 0xffffffffffffL);
        if (!sCall) {
            sOurToTag = sRingingToTag;
        }
        sHeldInvite = rx;
        try {
            sendReply(buildResponse(rx, 100, "Trying", sId, null, null)
                    .getBytes(StandardCharsets.US_ASCII));
            sendReply(buildResponse(rx, 180, "Ringing", sId, sRingingToTag, null)
                    .getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            JoanTrace.note("app 180 send fail");
        }
        JoanSipBuilder.Cli cli = JoanSipBuilder.callingIdentity(rx);
        JoanTrace.note("app inbound INVITE tcp=" + sReplyTcp
                + " waiting=" + sCall
                + " number=" + (cli.withheld || cli.uri.isEmpty() ? "no" : "yes")
                + " name=" + (cli.name.isEmpty() ? "no" : "yes")
                + " offer=" + JoanSipBuilder.codecSummary(offer));
        if (sApp != null) {
            JoanMmTelFeature.onIncomingCall(sApp, cli.uri, cli.name,
                    JoanSipBuilder.header(rx, "Call-ID"));
        }
    }

    /** Inbound MESSAGE transactions already answered, for retransmits. */
    private static final java.util.LinkedHashMap<String, Boolean> sSmsSeen =
            new java.util.LinkedHashMap<String, Boolean>(64, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(
                        java.util.Map.Entry<String, Boolean> e) {
                    return size() > 32;
                }
            };

    /**
     * A MESSAGE from the network: a text for us, a status report, or the
     * RP-ACK / RP-ERROR that settles a text we sent (TS 24.341 5.3.1.3,
     * 5.3.2.3).
     *
     * <p>The 200 goes out before the platform has seen the text. That is
     * the specified order, not a shortcut: the SIP transaction only says
     * the MESSAGE arrived, and whether the text was stored is reported
     * separately by the RP-ACK we send once it has been.
     *
     * <p>A retransmission is answered again and delivered once. Over UDP
     * the network repeats the request until it sees our 200, and handing
     * each copy to the platform would show the user the same text several
     * times.
     */
    private static void handleSmsMessage(String rx) {
        String cid = JoanSipBuilder.header(rx, "Call-ID");
        int cseq = JoanSipBuilder.cseqForMethod(rx, "MESSAGE");
        String ct = JoanSipBuilder.header(rx, "Content-Type");
        if (ct == null || !ct.trim().toLowerCase(java.util.Locale.ROOT)
                .startsWith(JoanSms.CONTENT_TYPE)) {
            /* Page-mode chat, or the 3GPP2 format: say what we do take. */
            JoanTrace.note("sms rx unsupported content type; 415");
            try {
                sendReply(buildResponse(rx, 415, "Unsupported Media Type",
                        sId, "sms", null, "Accept: " + JoanSms.CONTENT_TYPE)
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (Exception ignored) {
                // the sender retransmits
            }
            return;
        }
        String text = JoanSipBuilder.bodyOf(rx);
        String clen = JoanSipBuilder.header(rx, "Content-Length");
        if (clen != null) {
            try {
                int n = Integer.parseInt(clen.trim());
                if (n >= 0 && n < text.length()) {
                    text = text.substring(0, n);
                }
            } catch (NumberFormatException ignored) {
                // take the whole remainder, as a datagram delivers it
            }
        }
        byte[] body = text.getBytes(StandardCharsets.ISO_8859_1);
        boolean decodable = JoanSmsRp.decode(body) != null;
        String key = cid + "#" + cseq;
        boolean repeat;
        synchronized (sSmsSeen) {
            repeat = sSmsSeen.containsKey(key);
            if (!repeat && decodable) {
                sSmsSeen.put(key, Boolean.TRUE);
            }
        }
        try {
            sendReply(buildResponse(rx, decodable ? 200 : 400,
                    decodable ? "OK" : "Bad Request", sId, "sms", null)
                    .getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            /* Unanswered, the network sends it again; delivering now
             * would deliver twice. Forget it and take the repeat. */
            synchronized (sSmsSeen) {
                sSmsSeen.remove(key);
            }
            JoanTrace.note("sms rx reply " + e.getClass().getSimpleName());
            return;
        }
        if (!decodable) {
            JoanTrace.note("sms rx undecodable len=" + body.length + "; 400");
            return;
        }
        if (repeat) {
            JoanTrace.note("sms rx retransmit; 200 resent");
            return;
        }
        /* TS 24.341 5.3.2.4: the RP-ACK goes to the IP-SM-GW named in the
         * P-Asserted-Identity of this request. From is the fallback for a
         * core that asserts nothing. */
        String reply = JoanSipBuilder.uriOf(
                JoanSipBuilder.header(rx, "P-Asserted-Identity"));
        if (reply == null) {
            reply = JoanSipBuilder.uriOf(JoanSipBuilder.header(rx, "From"));
        }
        JoanSms.onMessage(body, reply, cid);
    }

    /**
     * Send one standalone MESSAGE with a relay-layer body and wait for
     * its final response.
     *
     * <p>Over UDP the request is repeated on RFC 3261's Timer E schedule
     * until something answers; over a stream it is sent once, because a
     * second copy there is a second request.
     *
     * @return the final status, 0 when nothing answered, -1 when there
     *         is no registration to send on
     */
    static int sendSms(String target, byte[] body, String inReplyTo) {
        if (!sReg || sId == null || sPublicId == null
                || sPublicId.isEmpty()) {
            return -1;
        }
        JoanSipBuilder.Id id = idSnapshot();
        JoanSipBuilder.Dialog dlg = new JoanSipBuilder.Dialog();
        byte[] pkt = JoanSipBuilder.buildSmsMessage(id, dlg, target,
                sServiceRoute, sSecVerify, sPani, inReplyTo, body);
        if (pkt == null) {
            return -1;
        }
        NonInviteWait w = new NonInviteWait(dlg.callId, dlg.cseq, "MESSAGE",
                dlg.branch, null, dlg.fromTag, "");
        String key = w.callId + "#MESSAGE#" + w.cseq;
        sNonInviteWaits.put(key, w);
        try {
            Socket tcp = sTcpClient;
            boolean stream = (sReplyTcp && sTcpPeer != null)
                    || (tcp != null && !tcp.isClosed());
            for (int i = 0; i < sSmsWaitsMs.length; i++) {
                if (i == 0 || !stream) {
                    sendReply(pkt);
                }
                String rx = waitNonInviteFinal(w, sSmsWaitsMs[i]);
                if (rx != null) {
                    JoanSipBuilder.Reply p = JoanSipBuilder.parseReply(rx);
                    return p == null ? 0 : p.status;
                }
            }
            return 0;
        } catch (Exception e) {
            JoanTrace.note("sms send " + e.getClass().getSimpleName());
            return 0;
        } finally {
            sNonInviteWaits.remove(key, w);
        }
    }

    /** Timer E intervals for a MESSAGE; shortened by the offline tests. */
    static volatile int[] sSmsWaitsMs = {500, 1000, 2000, 4000, 4000, 4000};

    /** The home domain of the current registration, or null. */
    static String homeRealm() {
        JoanSipBuilder.Id id = sId;
        return id == null ? null : id.realm;
    }

    private static boolean referWaitNeeded(String method) {
        return "REFER".equals(method) || "SUBSCRIBE".equals(method);
    }

    /**
     * The caller gave up while we were ringing.
     *
     * CANCEL used to fall off the end of handleInbound, which had two
     * consequences. Telecom was never told, so the dialer went on ringing
     * for a call the network had already abandoned. And sHeldInvite --
     * cleared only by answer() and reject() -- stayed set forever, so the
     * busy guard above answered 486 to every later inbound INVITE and the
     * phone silently stopped receiving calls until the process restarted.
     *
     * Answer the CANCEL, 487 the INVITE it names, and let go of the dialog.
     */
    private static void handleCancel(String rx) {
        String held;
        synchronized (LOCK) {
            held = sHeldInvite;
        }
        String callId = JoanSipBuilder.header(rx, "Call-ID");
        int cancelCseq = JoanSipBuilder.cseqForMethod(rx, "CANCEL");
        int inviteCseq = held != null
                ? JoanSipBuilder.cseqForMethod(held, "INVITE") : -1;
        boolean mine = held != null && callId != null
                && callId.equals(JoanSipBuilder.header(held, "Call-ID"))
                && cancelCseq > 0 && cancelCseq == inviteCseq;
        String tag = sRingingToTag != null ? sRingingToTag
                : (sOurToTag != null ? sOurToTag : "x");
        /* A UAS answers the CANCEL transaction either way. */
        try {
            if (mine) {
                sendReply(buildResponse(rx, 200, "OK", sId, tag, null)
                        .getBytes(StandardCharsets.US_ASCII));
            } else {
                sendReply(buildResponse(rx, 481,
                        "Call/Transaction Does Not Exist", sId, tag, null)
                        .getBytes(StandardCharsets.US_ASCII));
            }
        } catch (Exception ignored) {
            // ignore
        }
        JoanTrace.note("app inbound CANCEL held=" + (held != null)
                + " matched=" + mine);
        if (!mine) {
            return;
        }
        try {
            sendReply(buildResponse(held, 487, "Request Terminated",
                    sId, tag, null).getBytes(StandardCharsets.US_ASCII));
        } catch (Exception ignored) {
            // ignore
        }
        synchronized (LOCK) {
            if (sHeldInvite == held) {
                sHeldInvite = null;
            }
        }
        if (!sCall) {
            sOurToTag = null;
        }
        sRingingToTag = null;
        if (callId != null) {
            JoanMmTelFeature.onDialogEnded(callId);
        } else {
            JoanMmTelFeature.onCallEndedRemotely();
        }
    }

    private static FileDescriptor tcpListen(int port, IpSecTransform inXf,
                                            IpSecTransform outXf) {
        try {
            int af = (sLocal instanceof Inet6Address)
                    ? OsConstants.AF_INET6 : OsConstants.AF_INET;
            FileDescriptor fd = Os.socket(af, OsConstants.SOCK_STREAM,
                    OsConstants.IPPROTO_TCP);
            Os.setsockoptInt(fd, OsConstants.SOL_SOCKET,
                    OsConstants.SO_REUSEADDR, 1);
            if (sNet != null) {
                sNet.bindSocket(fd);
            }
            Os.bind(fd, sLocal, port);
            applyXf(fd, inXf, outXf);
            Os.listen(fd, 4);
            JoanTrace.note("tcp listen port=" + port);
            return fd;
        } catch (Exception e) {
            JoanTrace.note("tcp listen fail " + e.getClass().getSimpleName());
            return null;
        }
    }

    private static void applyXf(FileDescriptor fd, IpSecTransform inXf,
                                IpSecTransform outXf) {
        if (sIpsec == null || fd == null) {
            return;
        }
        if (inXf != null) {
            try {
                sIpsec.applyTransportModeTransform(fd,
                        IpSecManager.DIRECTION_IN, inXf);
            } catch (Exception e) {
                JoanTrace.note("tcp in xf " + e.getClass().getSimpleName());
            }
        }
        if (outXf != null) {
            try {
                sIpsec.applyTransportModeTransform(fd,
                        IpSecManager.DIRECTION_OUT, outXf);
            } catch (Exception e) {
                JoanTrace.note("tcp out xf " + e.getClass().getSimpleName());
            }
        }
    }

    private static String pollTcp() {
        String buffered = JoanSipBuilder.extractOne(sTcpAcc);
        if (buffered != null) return buffered;
        FileDescriptor got = acceptOne(sTcpS, sInS, sOutS);
        if (got == null) {
            got = acceptOne(sTcpC, sInC, sOutC);
        }
        FileDescriptor peer = sTcpPeer;
        if (got == null && peer == null) {
            return null;
        }
        if (got != null) {
            closeFd(sTcpPeer);
            sTcpPeer = got;
            sTcpAcc.setLength(0);
            sReplyTcp = true;
            JoanTrace.note("tcp accept");
        }
        peer = sTcpPeer;
        if (peer == null) {
            return null;
        }
        try {
            StructPollfd p = new StructPollfd();
            p.fd = peer;
            p.events = (short) OsConstants.POLLIN;
            if (Os.poll(new StructPollfd[] { p }, 40) <= 0) {
                return null;
            }
            byte[] buf = new byte[4096];
            int n = Os.read(peer, buf, 0, buf.length);
            if (n <= 0) {
                closeFd(sTcpPeer);
                sTcpPeer = null;
                sReplyTcp = false;
                return null;
            }
            sTcpAcc.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
            return JoanSipBuilder.extractOne(sTcpAcc);
        } catch (Exception e) {
            JoanTrace.note("tcp read " + e.getClass().getSimpleName());
            closeFd(sTcpPeer);
            sTcpPeer = null;
            sReplyTcp = false;
            return null;
        }
    }

    private static FileDescriptor acceptOne(FileDescriptor ls,
                                            IpSecTransform inXf,
                                            IpSecTransform outXf) {
        if (ls == null) {
            return null;
        }
        try {
            StructPollfd p = new StructPollfd();
            p.fd = ls;
            p.events = (short) OsConstants.POLLIN;
            if (Os.poll(new StructPollfd[] { p }, 0) <= 0) {
                return null;
            }
            InetSocketAddress peer = new InetSocketAddress(0);
            FileDescriptor c = Os.accept(ls, peer);
            applyXf(c, inXf, outXf);
            return c;
        } catch (Exception e) {
            return null;
        }
    }

    private static void sendReply(byte[] pkt) throws Exception {
        OldTransport old = sRxOld.get();
        if (old != null && pkt.length > 8 && pkt[0] == 'S' && pkt[1] == 'I'
                && pkt[2] == 'P' && pkt[3] == '/') {
            try {
                old.reply(pkt);
                return;
            } catch (Exception e) {
                JoanTrace.note("app old transport reply "
                        + e.getClass().getSimpleName());
            }
        }
        FileDescriptor peer = sReplyTcp ? sTcpPeer : null;
        if (peer != null) {
            pkt = packetForTransport(pkt, true);
            int off = 0;
            while (off < pkt.length) {
                int n = Os.write(peer, pkt, off, pkt.length - off);
                if (n <= 0) {
                    throw new java.io.IOException("tcp write");
                }
                off += n;
            }
            JoanSipCapture.call("sent", new String(pkt, StandardCharsets.US_ASCII));
            return;
        }
        send(sSockC, sPcscf, sPcscfPortS, pkt);
    }

    /** Change header ASCII without re-encoding arbitrary body octets. */
    private static byte[] packetForTransport(byte[] pkt, boolean tcp) {
        String before = new String(pkt, StandardCharsets.ISO_8859_1);
        String after = JoanSipBuilder.retargetRequestVia(before, tcp);
        return after == before ? pkt : after.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static void closeFd(FileDescriptor fd) {
        if (fd == null) {
            return;
        }
        try {
            Os.close(fd);
        } catch (Exception ignored) {
            // ignore
        }
    }


    private static String buildResponse(String req, int code, String reason,
                                        JoanSipBuilder.Id id, String toTag,
                                        String sdp) {
        return buildResponse(req, code, reason, id, toTag, sdp, null);
    }

    private static String buildResponse(String req, int code, String reason,
                                        JoanSipBuilder.Id id, String toTag,
                                        String sdp, String extraHeaders) {
        java.util.List<String> vias = JoanSipBuilder.headers(req, "Via");
        java.util.List<String> rrs = JoanSipBuilder.headers(req, "Record-Route");
        String from = JoanSipBuilder.header(req, "From");
        String to = JoanSipBuilder.header(req, "To");
        String callId = JoanSipBuilder.header(req, "Call-ID");
        String cseq = JoanSipBuilder.header(req, "CSeq");
        if (to != null && to.indexOf("tag=") < 0 && toTag != null) {
            to = to + ";tag=" + toTag;
        }
        String host = JoanSipBuilder.bracket(id.localIp);
        String contactUser = "joan";
        if (sPublicId != null && !sPublicId.isEmpty()) {
            String aor = sPublicId;
            if (aor.startsWith("sip:")) {
                aor = aor.substring(4);
            } else if (aor.startsWith("tel:")) {
                aor = aor.substring(4);
            }
            int at = aor.indexOf('@');
            contactUser = at >= 0 ? aor.substring(0, at) : aor;
        }
        StringBuilder a = new StringBuilder(800);
        a.append("SIP/2.0 ").append(code).append(' ').append(reason)
                .append("\r\n");
        for (String via : vias) {
            a.append("Via: ").append(via).append("\r\n");
        }
        for (String rr : rrs) {
            a.append("Record-Route: ").append(rr).append("\r\n");
        }
        if (from != null) {
            a.append("From: ").append(from).append("\r\n");
        }
        if (to != null) {
            a.append("To: ").append(to).append("\r\n");
        }
        if (callId != null) {
            a.append("Call-ID: ").append(callId).append("\r\n");
        }
        if (cseq != null) {
            a.append("CSeq: ").append(cseq).append("\r\n");
        }
        /* RFC 7989 s7: our UUID for this Call-ID, the request's as
         * remote. Only when the request carried one -- see
         * JoanSipBuilder.sessionIdMirror. */
        a.append(JoanSipBuilder.sessionIdMirror(req));
        a.append("Contact: <sip:").append(contactUser).append('@')
                .append(host).append(':').append(id.contactPort).append(">\r\n");
        if (extraHeaders != null && !extraHeaders.isEmpty()) {
            a.append(extraHeaders);
            if (!extraHeaders.endsWith("\r\n")) {
                a.append("\r\n");
            }
        }
        if (sdp != null) {
            a.append("Content-Type: application/sdp\r\n");
            a.append("Content-Length: ").append(sdp.length()).append("\r\n\r\n");
            a.append(sdp);
        } else {
            a.append("Content-Length: 0\r\n\r\n");
        }
        return a.toString();
    }

    private static void send(DatagramSocket s, InetAddress dest, int port,
                             byte[] pkt) throws Exception {
        Socket tcp = sTcpClient;
        if (tcp != null && !tcp.isClosed()) {
            pkt = packetForTransport(pkt, true);
            OutputStream os = tcp.getOutputStream();
            os.write(pkt);
            os.flush();
        } else {
            pkt = packetForTransport(pkt, false);
            s.send(new DatagramPacket(pkt, pkt.length, dest, port));
        }
        /* Capture exactly the finalized packet, only after a successful
         * local write. The accepted-peer writer has its own capture site. */
        JoanSipCapture.call("sent", new String(pkt, StandardCharsets.US_ASCII));
    }

    private static String recvEither(int timeoutMs) {
        if (timeoutMs <= 0) {
            return null;
        }
        String tcp = recvTcpClient(Math.min(200, timeoutMs));
        if (tcp != null) {
            JoanSipCapture.call("received", tcp);
            return tcp;
        }
        byte[] buf = new byte[4096];
        String a = JoanAppRegister.tryRecv(sSockC, buf, Math.min(200, timeoutMs));
        if (a != null) {
            JoanSipCapture.call("received", a);
            return a;
        }
        /* The server socket is where the P-CSCF delivers requests TO us,
         * so this is the inbound-call path. Missing it would leave a
         * capture that explains outgoing calls and says nothing about
         * incoming ones. */
        String b = JoanAppRegister.tryRecv(sSockS, buf, Math.min(200, timeoutMs));
        if (b != null) {
            JoanSipCapture.call("received", b);
        }
        return b;
    }

    private static String recvTcpClient(int timeoutMs) {
        String buffered = JoanSipBuilder.extractOne(sTcpClientAcc);
        if (buffered != null) return buffered;
        if (sTcpClient == null || sTcpClient.isClosed()) {
            return null;
        }
        try {
            sTcpClient.setSoTimeout(Math.max(1, timeoutMs));
            InputStream is = sTcpClient.getInputStream();
            byte[] buf = new byte[4096];
            int n = is.read(buf);
            if (n <= 0) {
                return null;
            }
            sTcpClientAcc.append(new String(buf, 0, n, StandardCharsets.ISO_8859_1));
            return JoanSipBuilder.extractOne(sTcpClientAcc);
        } catch (SocketTimeoutException e) {
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static int headerRseq(String msg) {
        String v = JoanSipBuilder.header(msg, "RSeq");
        if (v == null) {
            return 0;
        }
        try {
            int sp = v.indexOf(' ');
            return Integer.parseInt(sp < 0 ? v : v.substring(0, sp));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String h_of(String msg) {
        return JoanSipBuilder.header(msg, "To");
    }

    /** Body after the first CRLFCRLF, or "". */
    private static String bodyOfMsg(String msg) {
        int i = msg.indexOf("\r\n\r\n");
        return i < 0 ? "" : msg.substring(i + 4);
    }

    /** Final status inside a message/sipfrag body, or -1. */
    private static int sipfragFinalStatus(String body) {
        if (body == null || !body.startsWith("SIP/2.0 ")) {
            return -1;
        }
        try {
            return Integer.parseInt(body.substring(8, 11).trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** id= value of an "Event: refer;id=N" header, or null. */
    private static String referEventId(String event) {
        if (event == null || !event.toLowerCase(java.util.Locale.ROOT)
                .startsWith("refer")) {
            return null;
        }
        int i = event.indexOf("id=");
        if (i < 0) {
            return null;
        }
        int v = i + 3;
        int e = v;
        while (e < event.length() && Character.isDigit(event.charAt(e))) {
            e++;
        }
        return e > v ? event.substring(v, e) : null;
    }

    private static void releaseLocked() {
        releaseLocked(true);
    }

    /** @param clearDialogs false while a refresh keeps live dialogs. */
    private static void releaseLocked(boolean clearDialogs) {
        sReg = false;
        if (!clearDialogs) {
            /* Keep dialogs and call state; close only transports/SA so the
             * adopt path can install the fresh binding around them. */
            closeFd(sTcpPeer);
            closeFd(sTcpS);
            closeFd(sTcpC);
            sTcpPeer = sTcpS = sTcpC = null;
            sReplyTcp = false;
            if (sTcpClient != null) {
                try { sTcpClient.close(); } catch (Exception ignored) { }
                sTcpClient = null;
            }
            sTcpClientAcc.setLength(0);
            sInviteWaits.clear();
            sNonInviteWaits.clear();
            for (InviteFlight f : sInviteFlights.values()) {
                f.result.complete("ERR binding released");
            }
            sInviteFlights.clear();
            closeTransportLocked();
            return;
        }
        sCall = false;
        sLiveHeld = false;
        sRegEventSubscribed = false;
        sessionTimerStop("binding released");
        sParked = null;
        sInviteWaits.clear();
        for (InviteFlight f : sInviteFlights.values()) f.result.complete("ERR binding released");
        sInviteFlights.clear();
        sInviteAcks.clear();
        sNonInviteWaits.clear();
        sMergedDialogIds.clear();
        sHeldInvite = null;
        sInvite200 = null;
        sRingingToTag = null;
        sOurToTag = null;
        sConfFocusCallId = null;
        sDlg = null;
        sDest = null;
        sTarget = null;
        sRoute = null;
        sToHdr = null;
        sFromHdr = null;
        sMediaIp = null;
        sMediaPort = 0;
        sMediaRtcpPort = 0;
        sMediaPt = 0;
        sMediaAmrBitrate = 0;
        sMediaAmrOct = false;
        sMediaAmrMaxMode = -1;
        sMediaTePt = 0;
        sMediaAmrWb = null;
        sMediaMux = false;
        sExpiresSec = 0;
        sRegisteredAtMs = 0;
        closeFd(sTcpPeer);
        closeFd(sTcpS);
        closeFd(sTcpC);
        sTcpPeer = sTcpS = sTcpC = null;
        sReplyTcp = false;
        if (sTcpClient != null) {
            try {
                sTcpClient.close();
            } catch (Exception ignored) {
                // ignore
            }
            sTcpClient = null;
        }
        sTcpClientAcc.setLength(0);
        closeTransportLocked();
    }

    /** UDP sockets, IPsec SAs, and the listen thread. Dialogs stay. */
    private static void closeTransportLocked() {
        closeOldLocked();
        if (sListen != null) {
            sListen.interrupt();
            sListen = null;
        }
        if (sIpsec != null) {
            try {
                if (sSockC != null) {
                    sIpsec.removeTransportModeTransforms(sSockC);
                }
                if (sSockS != null) {
                    sIpsec.removeTransportModeTransforms(sSockS);
                }
            } catch (Exception ignored) {
                // ignore
            }
        }
        if (sSockC != null) {
            sSockC.close();
            sSockC = null;
        }
        if (sSockS != null) {
            sSockS.close();
            sSockS = null;
        }
        if (sHeld != null) {
            for (AutoCloseable c : sHeld) {
                if (c != null) {
                    try {
                        c.close();
                    } catch (Exception ignored) {
                        // ignore
                    }
                }
            }
            sHeld = null;
        }
        sOutC = sInC = sOutS = sInS = null;
        sIpsec = null;
    }
}
