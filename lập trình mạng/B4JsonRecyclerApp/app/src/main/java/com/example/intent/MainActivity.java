package com.example.intent;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Tải mảng JSON từ API công khai (JSONPlaceholder) và hiển thị bằng {@link RecyclerView}.
 */
public class MainActivity extends AppCompatActivity {

    private static final String USERS_URL = "https://jsonplaceholder.typicode.com/users";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Button btnLoad;
    private UserAdapter adapter;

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
        RecyclerView recycler = findViewById(R.id.recycler_users);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        adapter = new UserAdapter(user -> {
            String msg = getString(
                    R.string.toast_user_detail, user.getEmail(), user.getPhone(), user.getWebsite());
            Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
        });
        recycler.setAdapter(adapter);

        btnLoad.setOnClickListener(v -> loadUsers());
    }

    private void loadUsers() {
        btnLoad.setEnabled(false);
        executor.execute(() -> {
            try {
                List<User> loaded = fetchUsers();
                mainHandler.post(() -> {
                    adapter.setUsers(loaded);
                    btnLoad.setEnabled(true);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    btnLoad.setEnabled(true);
                    Toast.makeText(MainActivity.this, R.string.load_error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private List<User> fetchUsers() throws Exception {
        URL url = new URL(USERS_URL);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(15_000);
        conn.setReadTimeout(15_000);
        try {
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new Exception("HTTP " + code);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
            }
            JSONArray array = new JSONArray(sb.toString());
            List<User> list = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                int id = o.optInt("id", 0);
                String name = o.optString("name", "");
                String email = o.optString("email", "");
                String phone = o.optString("phone", "");
                String website = o.optString("website", "");
                list.add(new User(id, name, email, phone, website));
            }
            return list;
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
