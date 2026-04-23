package com.example.intent;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.View;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bài 7: Đo độ trễ tới host — HTTP(S) RTT, TCP handshake (port 443), hoặc lệnh ping hệ thống (nếu khả dụng).
 */
public class MainActivity extends AppCompatActivity {

    private static final int SAMPLES = 4;
    private static final int TCP_PORT = 443;
    private static final int TCP_TIMEOUT_MS = 10_000;
    private static final int HTTP_TIMEOUT_MS = 12_000;

    private static final Pattern PING_TIME = Pattern.compile("time=([0-9.]+)\\s*ms", Pattern.CASE_INSENSITIVE);
    private static final Pattern PING_TIME_LT = Pattern.compile("time<([0-9.]+)\\s*ms", Pattern.CASE_INSENSITIVE);

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private TextInputEditText etHost;
    private RadioGroup rgMethod;
    private MaterialButton btnRun;
    private View progress;
    private TextView txtResult;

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

        etHost = findViewById(R.id.et_host);
        rgMethod = findViewById(R.id.rg_method);
        btnRun = findViewById(R.id.btn_run);
        progress = findViewById(R.id.progress);
        txtResult = findViewById(R.id.txt_result);

        btnRun.setOnClickListener(v -> runTest());
    }

    private void runTest() {
        String raw = etHost.getText() != null ? etHost.getText().toString() : "";
        String host = normalizeHost(raw);
        if (TextUtils.isEmpty(host)) {
            Toast.makeText(this, R.string.toast_host_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        int checked = rgMethod.getCheckedRadioButtonId();
        if (checked == R.id.rb_http) {
            executor.execute(() -> measureAndShow(host, "HTTP(S)", () -> rttHttp(host)));
        } else if (checked == R.id.rb_tcp) {
            executor.execute(() -> measureAndShow(host, "TCP :443", () -> rttTcp(host)));
        } else {
            executor.execute(() -> doIcmpAndShow(host));
        }
    }

    private void setBusy(boolean busy) {
        mainHandler.post(() -> {
            progress.setVisibility(busy ? View.VISIBLE : View.GONE);
            btnRun.setEnabled(!busy);
        });
    }

    private void measureAndShow(String host, String label, LatencyOneShot oneShot) {
        setBusy(true);
        try {
            List<Long> samples = new ArrayList<>();
            for (int i = 0; i < SAMPLES; i++) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                long ms = oneShot.run();
                samples.add(Math.max(0, ms));
                if (i < SAMPLES - 1) {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
            long min = min(samples);
            long max = max(samples);
            double sum = 0;
            for (long x : samples) {
                sum += x;
            }
            double avg = sum / samples.size();
            StringBuilder sb = new StringBuilder();
            sb.append(label).append(" → ").append(host).append("\n");
            sb.append(String.format(Locale.US, "Trung bình: %.0f ms\n", avg));
            sb.append(String.format(Locale.US, "Nhỏ nhất: %d ms · Lớn nhất: %d ms\n", min, max));
            sb.append("Mỗi lần: ");
            for (int i = 0; i < samples.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(samples.get(i)).append("ms");
            }
            String finalText = sb.toString();
            mainHandler.post(() -> {
                if (!isFinishing()) {
                    txtResult.setText(finalText);
                }
            });
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "error";
            mainHandler.post(() -> {
                if (!isFinishing()) {
                    txtResult.setText(getString(R.string.result_error, msg));
                    Toast.makeText(this, R.string.toast_failed, Toast.LENGTH_LONG).show();
                }
            });
        } finally {
            setBusy(false);
        }
    }

    private void doIcmpAndShow(String host) {
        setBusy(true);
        try {
            long t = rttIcmpSystemPing(host);
            String text = t >= 0
                    ? getString(R.string.result_icmp_ok, host, t)
                    : getString(R.string.result_icmp_fail, host);
            mainHandler.post(() -> {
                if (!isFinishing()) {
                    txtResult.setText(text);
                }
            });
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "error";
            mainHandler.post(() -> {
                if (!isFinishing()) {
                    txtResult.setText(getString(R.string.result_error, msg));
                }
            });
        } finally {
            setBusy(false);
        }
    }

    @FunctionalInterface
    private interface LatencyOneShot {
        long run() throws Exception;
    }

    private long rttHttp(String h) throws Exception {
        URL url = new URL("https://" + h + "/");
        long t0 = SystemClock.elapsedRealtime();
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setRequestMethod("GET");
        c.setConnectTimeout(HTTP_TIMEOUT_MS);
        c.setReadTimeout(HTTP_TIMEOUT_MS);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "B7PingTester/1.0");
        c.setRequestProperty("Connection", "close");
        int code;
        try {
            code = c.getResponseCode();
            try (InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream()) {
                if (in != null) {
                    byte[] buf = new byte[512];
                    in.read(buf);
                }
            }
        } finally {
            c.disconnect();
        }
        return SystemClock.elapsedRealtime() - t0;
    }

    private long rttTcp(String host) throws Exception {
        long t0 = SystemClock.elapsedRealtime();
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, TCP_PORT), TCP_TIMEOUT_MS);
        }
        return SystemClock.elapsedRealtime() - t0;
    }

    /**
     * Thử gọi lệnh ping hệ thống (một lần). Một số thiết bị/Android không cho phép — trả về -1.
     */
    private long rttIcmpSystemPing(String host) {
        Long r = runSystemPingAndParse(host, "/system/bin/ping");
        if (r != null) {
            return r;
        }
        r = runSystemPingAndParse(host, "ping");
        if (r != null) {
            return r;
        }
        return -1;
    }

    /**
     * @return thời gian(ms) từ chuỗi "time=… ms" hoặc 0 nếu "time<…", hoặc toàn bộ thời gian chạy lệnh nếu thành công nhưng không parse được; null nếu lỗi.
     */
    private Long runSystemPingAndParse(String host, String bin) {
        Process p = null;
        try {
            long t0 = SystemClock.elapsedRealtime();
            p = new ProcessBuilder(bin, "-c", "1", "-W", "3", host)
                    .redirectErrorStream(true)
                    .start();
            String out = readAll(p.getInputStream());
            int exit = p.waitFor();
            long wallMs = SystemClock.elapsedRealtime() - t0;
            Matcher m = PING_TIME.matcher(out);
            if (m.find()) {
                return Math.round(Double.parseDouble(m.group(1)));
            }
            m = PING_TIME_LT.matcher(out);
            if (m.find()) {
                return 0L;
            }
            if (exit == 0) {
                return wallMs;
            }
        } catch (Exception ignored) {
        } finally {
            if (p != null) {
                p.destroy();
            }
        }
        return null;
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in))) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    private static String normalizeHost(String input) {
        if (input == null) {
            return "";
        }
        String s = input.trim();
        if (s.isEmpty()) {
            return "";
        }
        try {
            if (s.contains("://")) {
                URI u = new URI(s);
                if (u.getHost() != null) {
                    return u.getHost();
                }
            }
        } catch (Exception ignored) {
        }
        int slash = s.indexOf('/');
        if (slash > 0) {
            s = s.substring(0, slash);
        }
        return s.trim();
    }

    private static long min(List<Long> xs) {
        long m = Long.MAX_VALUE;
        for (long x : xs) {
            m = Math.min(m, x);
        }
        return m;
    }

    private static long max(List<Long> xs) {
        long m = Long.MIN_VALUE;
        for (long x : xs) {
            m = Math.max(m, x);
        }
        return m;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
