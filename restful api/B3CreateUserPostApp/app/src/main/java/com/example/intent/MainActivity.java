package com.example.intent;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String USERS_URL = "https://jsonplaceholder.typicode.com/users";

    private TextInputLayout layoutName;
    private TextInputLayout layoutUsername;
    private TextInputLayout layoutEmail;
    private TextInputEditText inputName;
    private TextInputEditText inputUsername;
    private TextInputEditText inputEmail;
    private MaterialButton btnCreate;
    private ProgressBar progressPost;
    private TextView tvResponse;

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

        layoutName = findViewById(R.id.layout_name);
        layoutUsername = findViewById(R.id.layout_username);
        layoutEmail = findViewById(R.id.layout_email);
        inputName = findViewById(R.id.input_name);
        inputUsername = findViewById(R.id.input_username);
        inputEmail = findViewById(R.id.input_email);
        btnCreate = findViewById(R.id.btn_create_user);
        progressPost = findViewById(R.id.progress_post);
        tvResponse = findViewById(R.id.tv_response);

        btnCreate.setOnClickListener(v -> attemptCreateUser());
    }

    private void attemptCreateUser() {
        clearFieldErrors();

        String name = textOf(inputName);
        String username = textOf(inputUsername);
        String email = textOf(inputEmail);

        boolean ok = true;
        if (TextUtils.isEmpty(name)) {
            layoutName.setError(getString(R.string.error_required));
            ok = false;
        }
        if (TextUtils.isEmpty(username)) {
            layoutUsername.setError(getString(R.string.error_required));
            ok = false;
        }
        if (TextUtils.isEmpty(email)) {
            layoutEmail.setError(getString(R.string.error_required));
            ok = false;
        }
        if (!ok) {
            return;
        }

        btnCreate.setEnabled(false);
        progressPost.setVisibility(View.VISIBLE);
        tvResponse.setText(R.string.response_waiting);

        executor.execute(() -> {
            final String display;
            try {
                display = postCreateUser(name, username, email);
            } catch (IOException e) {
                display = getString(R.string.post_error_io, messageOrClass(e));
            } catch (JSONException e) {
                display = getString(R.string.post_error_json, messageOrClass(e));
            }

            runOnUiThread(() -> {
                progressPost.setVisibility(View.GONE);
                btnCreate.setEnabled(true);
                tvResponse.setText(display);
            });
        });
    }

    private void clearFieldErrors() {
        layoutName.setError(null);
        layoutUsername.setError(null);
        layoutEmail.setError(null);
    }

    private static String textOf(TextInputEditText editText) {
        CharSequence cs = editText.getText();
        return cs != null ? cs.toString().trim() : "";
    }

    private static String messageOrClass(Exception e) {
        String m = e.getMessage();
        return m != null && !m.isEmpty() ? m : e.getClass().getSimpleName();
    }

    private String postCreateUser(String name, String username, String email) throws IOException, JSONException {
        JSONObject body = new JSONObject();
        body.put("name", name);
        body.put("username", username);
        body.put("email", email);
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);

        HttpURLConnection conn = null;
        try {
            URL url = new URL(USERS_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(20_000);
            conn.setReadTimeout(20_000);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setFixedLengthStreamingMode(payload.length);
            conn.setDoOutput(true);

            try (OutputStream out = conn.getOutputStream()) {
                out.write(payload);
            }

            int code = conn.getResponseCode();
            String raw = readResponseBody(conn, code);
            String pretty = tryPrettyJson(raw);

            return getString(R.string.response_format, code, pretty);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readResponseBody(HttpURLConnection conn, int code) throws IOException {
        InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        if (in == null) {
            return "";
        }
        return readFully(in);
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

    private static String tryPrettyJson(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        try {
            String trimmed = raw.trim();
            if (trimmed.startsWith("{")) {
                return new JSONObject(trimmed).toString(2);
            }
        } catch (JSONException ignored) {
            // fall through
        }
        return raw;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
