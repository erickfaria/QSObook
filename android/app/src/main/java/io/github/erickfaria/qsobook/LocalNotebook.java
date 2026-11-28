package io.github.erickfaria.qsobook;

import android.content.Context;
import android.net.Uri;

import java.security.SecureRandom;
import java.util.TimeZone;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class LocalNotebook {
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static CompletableFuture<LocalNotebook> running;

    final String origin;
    final String sessionCookie;
    private final int port;

    private LocalNotebook(int port, String secret) {
        this.port = port;
        origin = "http://127.0.0.1:" + port;
        sessionCookie = "qsobook-session=" + secret;
    }

    static synchronized CompletableFuture<LocalNotebook> open(Context context) {
        if (running == null || running.isCompletedExceptionally()) {
            Context app = context.getApplicationContext();
            running = CompletableFuture.supplyAsync(() -> {
                System.loadLibrary("qsobook");
                byte[] entropy = new byte[32];
                new SecureRandom().nextBytes(entropy);
                StringBuilder secret = new StringBuilder(64);
                for (byte value : entropy) {
                    secret.append(Character.forDigit((value & 0xff) >>> 4, 16));
                    secret.append(Character.forDigit(value & 15, 16));
                }
                int port = startServer(app.getNoBackupFilesDir().getAbsolutePath(),
                        TimeZone.getDefault().getID(), secret.toString());
                if (port == 0) {
                    throw new IllegalStateException("Could not open the notebook");
                }
                return new LocalNotebook(port, secret.toString());
            }, IO);
        }
        return running;
    }

    boolean owns(Uri uri) {
        return "http".equals(uri.getScheme()) && ("127.0.0.1:" + port).equals(uri.getEncodedAuthority());
    }

    private static native int startServer(String directory, String timezone, String secret);
}
