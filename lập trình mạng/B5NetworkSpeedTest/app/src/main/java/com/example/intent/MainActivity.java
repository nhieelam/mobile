package com.example.intent;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Bài 5: Đo tốc độ mạng bằng HTTP — GET tải dữ liệu có dung lượng xác định, POST gửi buffer đo tốc độ gửi.
 */
public class MainActivity extends AppCompatActivity {

    /**
     * Cloudflare trả về chính xác N byte qua HTTP GET (phù hợp đo tốc độ tải).
     */
    private static final String DOWNLOAD_TEST_URL = "https://speed.cloudflare.com/__down?bytes=1048576";

    private static final String UPLOAD_TEST_URL = "https://httpbin.org/post";
    private static final int UPLOAD_SIZE_BYTES = 256 * 1024;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private MaterialButton btnDownload;
    private MaterialButton btnUpload;
    private ProgressBar progress;
    private TextView txtDownloadResult;
    private TextView txtUploadResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        btnDownload = findViewById(R.id.btn_test_download);
        btnUpload = findViewById(R.id.btn_test_upload);
        progress = findViewById(R.id.progress);
        txtDownloadResult = findViewById(R.id.txt_download_result);
        txtUploadResult = findViewById(R.id.txt_upload_result);

        txtDownloadResult.setText(R.string.result_placeholder);
        txtUploadResult.setText(R.string.result_placeholder);

        btnDownload.setOnClickListener(v -> runDownloadTest());
        btnUpload.setOnClickListener(v -> runUploadTest());
    }

    private void setTesting(boolean testing) {
        progress.setVisibility(testing ? View.VISIBLE : View.GONE);
        btnDownload.setEnabled(!testing);
        btnUpload.setEnabled(!testing);
    }

    private void runDownloadTest() {
        setTesting(true);
        executor.execute(() -> {
            try {
                long[] bytesTime = downloadSpeedSample();
                long bytes = bytesTime[0];
                long ms = bytesTime[1];
                String line = formatSpeedLine(bytes, ms);
                mainHandler.post(() -> {
                    setTesting(false);
                    txtDownloadResult.setText(getString(R.string.result_download, line, bytes, ms));
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "error";
                mainHandler.post(() -> {
                    setTesting(false);
                    txtDownloadResult.setText(getString(R.string.result_error, msg));
                    Toast.makeText(this, R.string.toast_test_failed, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void runUploadTest() {
        setTesting(true);
        executor.execute(() -> {
            try {
                long[] bytesTime = uploadSpeedSample();
                long bytes = bytesTime[0];
                long ms = bytesTime[1];
                String line = formatSpeedLine(bytes, ms);
                mainHandler.post(() -> {
                    setTesting(false);
                    txtUploadResult.setText(getString(R.string.result_upload, line, bytes, ms));
                });
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "error";
                mainHandler.post(() -> {
                    setTesting(false);
                    txtUploadResult.setText(getString(R.string.result_error, msg));
                    Toast.makeText(this, R.string.toast_test_failed, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    /**
     * @return { bytes đã gửi/nhận, thời gian thân bài tính từ khi bắt đầu truyền dữ liệu (ms) }
     */
    private long[] downloadSpeedSample() throws Exception {
        URL url = new URL(DOWNLOAD_TEST_URL);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(30_000);
        conn.setReadTimeout(120_000);
        conn.setInstanceFollowRedirects(true);
        try {
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new Exception("HTTP " + code);
            }
            long t0 = SystemClock.elapsedRealtime();
            long total;
            try (InputStream in = conn.getInputStream()) {
                total = drainStream(in);
            }
            long t1 = SystemClock.elapsedRealtime();
            long ms = Math.max(1, t1 - t0);
            if (total <= 0) {
                throw new Exception("no data");
            }
            return new long[] { total, ms };
        } finally {
            conn.disconnect();
        }
    }

    private long[] uploadSpeedSample() throws Exception {
        byte[] body = new byte[UPLOAD_SIZE_BYTES];
        Arrays.fill(body, (byte) 0x41);

        URL url = new URL(UPLOAD_TEST_URL);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setConnectTimeout(30_000);
        conn.setReadTimeout(120_000);
        conn.setFixedLengthStreamingMode(body.length);
        conn.setRequestProperty("Content-Type", "application/octet-stream");
        long t0 = SystemClock.elapsedRealtime();
        try (OutputStream out = conn.getOutputStream()) {
            out.write(body);
        }
        int code = conn.getResponseCode();
        try (InputStream in = (code >= 400 ? conn.getErrorStream() : conn.getInputStream())) {
            if (in != null) {
                drainStream(in);
            }
        }
        long t1 = SystemClock.elapsedRealtime();
        long ms = Math.max(1, t1 - t0);
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code);
        }
        return new long[] { body.length, ms };
    }

    private static long drainStream(InputStream in) throws Exception {
        byte[] buf = new byte[32 * 1024];
        long total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
        }
        return total;
    }

    private static String formatSpeedLine(long bytes, long durationMs) {
        double seconds = durationMs / 1000.0;
        if (seconds <= 0) {
            seconds = 0.001;
        }
        double bitsPerSec = (bytes * 8.0) / seconds;
        double mbps = bitsPerSec / 1_000_000.0;
        double mebibytesPerSec = (bytes / 1024.0 / 1024.0) / seconds;
        return String.format(Locale.US, "%.2f Mbit/s · %.2f MiB/s", mbps, mebibytesPerSec);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
