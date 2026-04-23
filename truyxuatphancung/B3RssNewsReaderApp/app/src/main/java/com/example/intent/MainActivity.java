package com.example.intent;

import android.content.ActivityNotFoundException;
import android.content.Intent;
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
     * Ví dụ: RSS tiếng Việt, HTTPS. Có thể thay bằng nguồn khác (BBC, v.v.).
     */
    private static final String DEFAULT_RSS_URL = "https://vnexpress.net/rss/tin-moi-nhat.rss";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Button btnLoad;
    private ListView listRss;
    private TextView txtFeedUrl;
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
                        Toast.makeText(MainActivity.this, R.string.load_empty, Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    btnLoad.setEnabled(true);
                    Toast.makeText(MainActivity.this, R.string.load_error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    @NonNull
    private static List<RssItem> fetchRssItems(String rssUrl) throws IOException, XmlPullParserException {
        URL url = new URL(rssUrl);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(20_000);
        conn.setReadTimeout(20_000);
        conn.setRequestProperty("User-Agent", "B3RssNewsReader/1.0 (Android course)");
        try {
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + code);
            }
            try (InputStream in = conn.getInputStream()) {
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
