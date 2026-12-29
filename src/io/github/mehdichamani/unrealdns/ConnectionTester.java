package io.github.mehdichamani.unrealdns;

import android.content.Context;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.Date;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SNIServerName;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Measures TLS handshake latency and validates the certificate of a DoT endpoint (port 853). */
public final class ConnectionTester {

    public static final int PORT = 853;
    private static final int TIMEOUT_MS = 5000;

    public static final int ERROR_NONE = 0;
    public static final int ERROR_TIMEOUT = 1;
    public static final int ERROR_DNS = 2;
    public static final int ERROR_CERT = 3;
    public static final int ERROR_OTHER = 4;

    public static final class CheckResult {
        public boolean connected;
        public boolean certValid;
        public int latencyMs = -1;
        public long daysLeft = -1;
        public int errorType = ERROR_NONE;
        public String errorMessage;
    }

    private ConnectionTester() {
    }

    public static CheckResult test(String host) {
        CheckResult result = new CheckResult();
        if (host == null || host.trim().isEmpty()) {
            result.errorType = ERROR_OTHER;
            result.errorMessage = "empty host";
            return result;
        }
        String h = host.trim();
        SSLSocket socket = null;
        long start = System.nanoTime();
        try {
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            socket = (SSLSocket) factory.createSocket();
            socket.connect(new InetSocketAddress(h, PORT), TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);
            try {
                SSLParameters params = socket.getSSLParameters();
                params.setServerNames(Collections.<SNIServerName>singletonList(new SNIHostName(h)));
                socket.setSSLParameters(params);
            } catch (Throwable ignored) {
            }
            socket.startHandshake();
            result.latencyMs = (int) ((System.nanoTime() - start) / 1000000L);
            result.connected = true;

            SSLSession session = socket.getSession();
            java.security.cert.Certificate[] chain = session.getPeerCertificates();
            if (chain == null || chain.length == 0 || !(chain[0] instanceof X509Certificate)) {
                result.certValid = false;
                result.errorType = ERROR_CERT;
                return result;
            }
            X509Certificate cert = (X509Certificate) chain[0];
            boolean valid = true;
            try {
                cert.checkValidity(new Date());
            } catch (Throwable t) {
                valid = false;
            }
            boolean hostOk = false;
            try {
                hostOk = HttpsURLConnection.getDefaultHostnameVerifier().verify(h, session);
            } catch (Throwable ignored) {
            }
            if (!hostOk) {
                valid = false;
            }
            result.certValid = valid;
            long days = (cert.getNotAfter().getTime() - System.currentTimeMillis()) / 86400000L;
            result.daysLeft = days < 0 ? 0 : days;
            if (!valid) {
                result.errorType = ERROR_CERT;
            }
            return result;
        } catch (SocketTimeoutException e) {
            result.errorType = ERROR_TIMEOUT;
            result.errorMessage = e.getMessage();
            return result;
        } catch (UnknownHostException e) {
            result.errorType = ERROR_DNS;
            result.errorMessage = e.getMessage();
            return result;
        } catch (SSLException e) {
            result.latencyMs = (int) ((System.nanoTime() - start) / 1000000L);
            result.errorType = ERROR_CERT;
            result.certValid = false;
            result.errorMessage = e.getMessage();
            return result;
        } catch (IOException e) {
            result.errorType = ERROR_OTHER;
            result.errorMessage = e.getMessage();
            return result;
        } catch (Throwable t) {
            result.errorType = ERROR_OTHER;
            result.errorMessage = t.getMessage();
            return result;
        } finally {
            if (socket != null) {
                try {
                    socket.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    public static String format(Context context, CheckResult r) {
        if (r == null) {
            return context.getString(R.string.result_unreachable);
        }
        if (r.errorType == ERROR_NONE && r.certValid) {
            if (r.daysLeft >= 0) {
                return context.getString(R.string.result_ok, r.latencyMs, r.daysLeft);
            }
            return context.getString(R.string.result_ok_short, r.latencyMs);
        }
        if (r.errorType == ERROR_CERT) {
            return context.getString(R.string.result_cert_invalid);
        }
        if (r.errorType == ERROR_TIMEOUT) {
            return context.getString(R.string.result_timeout);
        }
        if (r.errorType == ERROR_DNS) {
            return context.getString(R.string.result_dns);
        }
        if (r.errorType == ERROR_OTHER) {
            String msg = r.errorMessage;
            if (msg == null || msg.isEmpty()) {
                return context.getString(R.string.result_unreachable);
            }
            return context.getString(R.string.result_error, msg);
        }
        return context.getString(R.string.result_unreachable);
    }
}
