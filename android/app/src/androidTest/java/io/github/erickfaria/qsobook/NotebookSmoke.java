package io.github.erickfaria.qsobook;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;

import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class NotebookSmoke extends Instrumentation {
    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override
    public void onStart() {
        Bundle result = new Bundle();
        Bundle report = new Bundle();
        report.putString("class", getClass().getName());
        report.putString("test", "offlineNotebook");
        report.putInt("numtests", 1);
        report.putInt("current", 1);
        sendStatus(1, report);
        Activity activity = null;
        try {
            Intent launch = new Intent(getTargetContext(), MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity = startActivitySync(launch);
            String callsign = String.format(Locale.ROOT, "ZZ0T%06X", SystemClock.elapsedRealtime() & 0xffffff);
            waitFor(activity, "location.pathname === '/' && !!document.querySelector('a[href=\"/round\"]')");
            evaluate(activity, "location.assign('/round')");
            waitFor(activity, "location.pathname === '/round' && document.readyState === 'complete'");
            evaluate(activity, """
                    (() => {
                      const start = document.querySelector('form[action="/round/start"]');
                      if (start) start.requestSubmit();
                    })()
                    """);
            waitFor(activity, "!!document.querySelector('form[action=\"/qso/entry\"]')");
            evaluate(activity, """
                    (() => {
                      const form = document.querySelector('form[action="/qso/entry"]');
                      form.elements.callsign.value = '%s';
                      form.elements.mode.value = 'FM';
                      form.elements.band.value = '2 m';
                      form.elements.confirmed.checked = true;
                      form.requestSubmit();
                    })()
                    """.formatted(callsign));
            waitFor(activity, "document.body.innerText.includes('" + callsign + "')");
            evaluate(activity, "location.assign('/history?q=" + callsign + "')");
            waitFor(activity, "location.pathname === '/history' && document.body.innerText.includes('" + callsign + "')");
            evaluate(activity, "location.assign('/data')");
            waitFor(activity, "!!document.querySelector('form[action=\"/data/backup\"]')");
            evaluate(activity, """
                    (() => {
                      const form = document.querySelector('form[action="/data/backup"]');
                      const body = new URLSearchParams(new FormData(form));
                      fetch(form.action, {method: 'POST', body}).then(async response => {
                        const signature = new TextDecoder().decode((await response.arrayBuffer()).slice(0, 15));
                        window.smokeBackupOK = response.ok && signature === 'SQLite format 3';
                      }).catch(() => { window.smokeBackupOK = false; });
                    })()
                    """);
            waitFor(activity, "window.smokeBackupOK === true");
            evaluate(activity, "location.assign('/privacy')");
            waitFor(activity, "location.pathname === '/privacy' && document.title.includes('privacidade')");
            result.putString("stream", "\nQSObook smoke passed on Android\n");
            sendStatus(0, report);
        } catch (Exception | AssertionError failure) {
            report.putString("stack", android.util.Log.getStackTraceString(failure));
            sendStatus(-2, report);
            result.putString("stream", "\nQSObook smoke failed: " + failure.getMessage() + "\n");
        } finally {
            if (activity != null) {
                Activity opened = activity;
                runOnMainSync(opened::finish);
            }
            finish(Activity.RESULT_OK, result);
        }
    }

    private void waitFor(Activity activity, String expression) throws InterruptedException {
        long deadline = SystemClock.elapsedRealtime() + 30_000;
        while (SystemClock.elapsedRealtime() < deadline) {
            if ("true".equals(evaluate(activity, expression))) return;
            SystemClock.sleep(250);
        }
        throw new AssertionError("Timed out waiting for " + expression);
    }

    private String evaluate(Activity activity, String expression) throws InterruptedException {
        CountDownLatch response = new CountDownLatch(1);
        AtomicReference<String> value = new AtomicReference<>();
        runOnMainSync(() -> {
            WebView web = findWebView(activity.findViewById(android.R.id.content));
            if (web == null) {
                response.countDown();
                return;
            }
            web.evaluateJavascript(expression, answer -> {
                value.set(answer);
                response.countDown();
            });
        });
        if (!response.await(5, TimeUnit.SECONDS)) throw new AssertionError("The WebView did not respond");
        return value.get();
    }

    private WebView findWebView(View view) {
        if (view instanceof WebView web) return web;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                WebView web = findWebView(group.getChildAt(i));
                if (web != null) return web;
            }
        }
        return null;
    }
}
