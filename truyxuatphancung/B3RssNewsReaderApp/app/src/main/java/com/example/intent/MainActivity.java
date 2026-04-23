package com.example.intent;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.xmlpull.v1.XmlPullParserException;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    /**
     * Nhiều báo chặn User-Agent giống bot → trả HTML/lỗi, parser sẽ ra 0 bài.
     * Dùng chuỗi giống trình duyệt thật thường ổn định hơn.
     */
    private static final String DEFAULT_RSS_URL = "https://vnexpress.net/rss/tin-moi-nhat.rss";
    private static final String BROWSER_LIKE_UA =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Mobile Safari/537.36 B3RssReader/1.0";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Button btnLoad;
    private ListView listRss;
    private TextView txtFeedUrl;
    private TextView txtStatus;
    private RssItemAdapter adapter;
    private final List<RssItem> items = new ArrayList<>();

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

        btnLoad = findViewById(R.id.btn_load);
        listRss = findViewById(R.id.list_rss);
        txtFeedUrl = findViewById(R.id.txt_feed_url);
        txtStatus = findViewById(R.id.txt_status);
        txtFeedUrl.setText(getString(R.string.feed_url_value, DEFAULT_RSS_URL));

        adapter = new RssItemAdapter(this, items);
        listRss.setAdapter(adapter);

        btnLoad.setOnClickListener(v -> loadRss());
        listRss.setOnItemClickListener((parent, view, position, id) -> {
            RssItem item = items.get(position);
            String link = item.getLink();
            if (link == null || link.isEmpty()) {
                return;
            }
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, R.string.open_link_error, Toast.LENGTH_LONG).show();
            }
        });

        loadRss();
    }

    private void loadRss() {
        btnLoad.setEnabled(false);
        txtStatus.setText(R.string.status_loading);
        txtStatus.setTextColor(Color.parseColor("#00695C"));
        final String url = DEFAULT_RSS_URL;
        executor.execute(() -> {
            try {
                List<RssItem> loaded = fetchRssItems(url);
                mainHandler.post(() -> {
                    items.clear();
                    items.addAll(loaded);
                    adapter.notifyDataSetChanged();
                    btnLoad.setEnabled(true);
                    if (items.isEmpty()) {
                        txtStatus.setText(R.string.load_empty);
                        txtStatus.setTextColor(Color.parseColor("#B71C1C"));
                        Toast.makeText(MainActivity.this, R.string.load_empty, Toast.LENGTH_LONG).show();
                    } else {
                        txtStatus.setText(getString(R.string.status_loaded, items.size()));
                        txtStatus.setTextColor(Color.parseColor("#00695C"));
                    }
                });
            } catch (Exception e) {
                String detail = e.getMessage();
                if (detail == null || detail.isEmpty()) {
                    detail = e.getClass().getSimpleName();
                }
                final String d = detail;
                mainHandler.post(() -> {
                    btnLoad.setEnabled(true);
                    txtStatus.setText(getString(R.string.load_error_detail, d));
                    txtStatus.setTextColor(Color.parseColor("#B71C1C"));
                    Toast.makeText(
                            MainActivity.this,
                            getString(R.string.load_error) + " " + d,
                            Toast.LENGTH_LONG
                    ).show();
                });
            }
        });
    }

    @NonNull
    private static List<RssItem> fetchRssItems(String rssUrl) throws IOException, XmlPullParserException {
        URL url = new URL(rssUrl);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(25_000);
        conn.setReadTimeout(25_000);
        conn.setRequestProperty("User-Agent", BROWSER_LIKE_UA);
        conn.setRequestProperty("Accept", "application/rss+xml, application/xml, text/xml, */*;q=0.8");
        conn.setRequestProperty("Accept-Language", "vi,en-US;q=0.9,en;q=0.8");
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code);
            }
            /* Đọc qua buffer: một số thiết bị ổn định hơn với luồng lớn */
            try (InputStream raw = conn.getInputStream();
                 InputStream in = new BufferedInputStream(raw, 8192)) {
                return RssParser.parse(in);
            }
        } finally {
            conn.disconnect();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
