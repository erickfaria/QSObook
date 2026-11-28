package io.github.erickfaria.qsobook;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NotebookDownloads {
    private static final Pattern FILENAME = Pattern.compile(
            "attachment; filename=\"(qsobook\\.adi|(?:qsobook|pre-restore)-[A-Za-z0-9-]+\\.db)\"");
    private static final Pattern TOKEN = Pattern.compile("[a-f0-9]{64}");

    private final Activity activity;
    private final int request;
    private boolean preparing;
    private File pending;

    NotebookDownloads(Activity activity, int request, Bundle state) {
        this.activity = activity;
        this.request = request;
        String staged = state == null ? null : state.getString("export");
        if (staged != null && staged.matches("qsobook-export--?[0-9]+\\.part")) {
            File candidate = new File(activity.getCacheDir(), staged);
            if (candidate.isFile()) pending = candidate;
        }
    }

    void saveState(Bundle state) {
        if (pending != null) state.putString("export", pending.getName());
    }

    void prepare(LocalNotebook notebook, String message) {
        if (preparing || pending != null) return;
        preparing = true;
        LocalNotebook.IO.execute(() -> {
            try {
                Download download = fetch(notebook, new JSONObject(message));
                activity.runOnUiThread(() -> openPicker(download));
            } catch (IOException | JSONException error) {
                activity.runOnUiThread(() -> {
                    preparing = false;
                    feedback(R.string.export_failed);
                });
            }
        });
    }

    private Download fetch(LocalNotebook notebook, JSONObject form) throws IOException, JSONException {
        String path = form.getString("path");
        if (!path.equals("/data/backup") && !path.equals("/data/export") && !path.equals("/data/recovery")) {
            throw new IOException("Invalid export path");
        }
        String token = form.getString("csrf");
        if (!TOKEN.matcher(token).matches()) throw new IOException("Invalid export form");
        String body = "csrf=" + token;
        if (path.equals("/data/recovery")) {
            body += "&name=" + URLEncoder.encode(form.getString("name"), "UTF-8");
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(notebook.origin + path)
                .openConnection(Proxy.NO_PROXY);
        try {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(5_000);
            connection.setReadTimeout(65_000);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            connection.setRequestProperty("Cookie", notebook.sessionCookie);
            connection.setRequestProperty("Origin", notebook.origin);
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream upload = connection.getOutputStream()) {
                upload.write(bytes);
            }
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Export failed");
            }
            String header = connection.getHeaderField("Content-Disposition");
            Matcher disposition = FILENAME.matcher(header == null ? "" : header);
            if (!disposition.matches()) throw new IOException("Invalid export filename");

            File staged = File.createTempFile("qsobook-export-", ".part", activity.getCacheDir());
            try (InputStream data = connection.getInputStream()) {
                long copied = Files.copy(data, staged.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                if (copied != connection.getContentLengthLong()) throw new IOException("Incomplete export");
                return new Download(staged, disposition.group(1), connection.getContentType());
            } catch (IOException error) {
                staged.delete();
                throw error;
            }
        } finally {
            connection.disconnect();
        }
    }

    @SuppressWarnings("deprecation")
    private void openPicker(Download download) {
        preparing = false;
        if (activity.isDestroyed() || activity.isFinishing()) {
            download.file.delete();
            return;
        }
        pending = download.file;
        Intent picker = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(download.mime)
                .putExtra(Intent.EXTRA_TITLE, download.name);
        try {
            activity.startActivityForResult(picker, request);
        } catch (android.content.ActivityNotFoundException error) {
            finish(null);
            feedback(R.string.export_failed);
        }
    }

    void finish(Uri destination) {
        File staged = pending;
        pending = null;
        if (staged == null) return;
        if (destination == null) {
            staged.delete();
            return;
        }
        LocalNotebook.IO.execute(() -> {
            try (OutputStream output = activity.getContentResolver().openOutputStream(destination, "wt")) {
                if (output == null) throw new IOException("Export destination unavailable");
                Files.copy(staged.toPath(), output);
            } catch (IOException | SecurityException error) {
                activity.runOnUiThread(() -> feedback(R.string.export_failed));
                return;
            } finally {
                staged.delete();
            }
            activity.runOnUiThread(() -> feedback(R.string.export_saved));
        });
    }

    private void feedback(int message) {
        if (!activity.isDestroyed()) Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }

    private static final class Download {
        final File file;
        final String name;
        final String mime;

        Download(File file, String name, String mime) {
            this.file = file;
            this.name = name;
            this.mime = mime;
        }
    }
}
