package com.example.intent;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Bài tập 2: GET https://jsonplaceholder.typicode.com/users — hiển thị danh sách trong TextView.
 */
public class MainActivity extends AppCompatActivity {

    private static final String USERS_URL = "https://jsonplaceholder.typicode.com/users";

    private static final String HTTP_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0.0.0 Mobile Safari/537.36 B2UserListGet/1.0";

    private TextView tvUsers;
    private ProgressBar progressLoad;
    private ScrollView scrollUsers;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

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

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        tvUsers = findViewById(R.id.tv_users);
        progressLoad = findViewById(R.id.progress_load);
        scrollUsers = findViewById(R.id.scroll_users);
        MaterialButton btnLoad = findViewById(R.id.btn_load_users);

        btnLoad.setOnClickListener(v -> loadUsers());

        loadUsers();
    }

    private void loadUsers() {
        tvUsers.setText(R.string.loading_users);
        progressLoad.setVisibility(View.VISIBLE);
        scrollUsers.setVisibility(View.INVISIBLE);

        executor.execute(() -> {
            String resultText;
            try {
                String json = httpGet(USERS_URL);
                List<User> users = parseUsers(json);
                resultText = formatUserList(users);
            } catch (IOException e) {
                resultText = getString(R.string.load_error, messageOrClass(e));
            } catch (JSONException e) {
                resultText = getString(R.string.parse_error, messageOrClass(e));
            }

            final String toShow = resultText;
            runOnUiThread(() -> {
                progressLoad.setVisibility(View.GONE);
                scrollUsers.setVisibility(View.VISIBLE);
                tvUsers.setText(toShow);
            });
        });
    }

    private static String messageOrClass(Exception e) {
        String m = e.getMessage();
        return m != null && !m.isEmpty() ? m : e.getClass().getSimpleName();
    }

    private List<User> parseUsers(String json) throws JSONException {
        List<User> list = new ArrayList<>();
        JSONArray arr = new JSONArray(json);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            try {
                int id = o.optInt("id", -1);
                String name = o.optString("name", "");
                String email = o.optString("email", "");
                String phone = o.optString("phone", "");
                String website = o.optString("website", "");
                list.add(new User(id, name, email, phone, website));
            } catch (Exception ignored) {
                // bỏ qua phần tử lỗi
            }
        }
        return list;
    }

    private String formatUserList(List<User> users) {
        if (users.isEmpty()) {
            return getString(R.string.list_empty);
        }
        StringBuilder sb = new StringBuilder();
        for (User u : users) {
            sb.append(u.getId()).append(". ").append(u.getName()).append('\n');
            sb.append(getString(R.string.user_line_email, u.getEmail())).append('\n');
            sb.append(getString(R.string.user_line_contact, u.getPhone(), u.getWebsite())).append("\n\n");
        }
        return sb.toString().trim();
    }

    private String httpGet(String urlString) throws IOException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(20_000);
            conn.setReadTimeout(20_000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", HTTP_USER_AGENT);

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code);
            }

            return readFully(conn.getInputStream());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readFully(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
