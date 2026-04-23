package com.example.check_network_connection;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String COUNTRIES_URL =
            "https://restcountries.com/v3.1/all?fields=name,capital,region,population";

    private ProgressBar progressBar;
    private TextView statusText;
    private RecyclerView countryList;
    private CountryAdapter adapter;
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

        progressBar = findViewById(R.id.progressBar);
        statusText = findViewById(R.id.statusText);
        countryList = findViewById(R.id.countryList);
        MaterialButton refreshButton = findViewById(R.id.refreshButton);

        adapter = new CountryAdapter();
        countryList.setLayoutManager(new LinearLayoutManager(this));
        countryList.setAdapter(adapter);

        refreshButton.setOnClickListener(v -> loadCountries());

        loadCountries();
    }

    private void loadCountries() {
        statusText.setVisibility(View.GONE);
        countryList.setVisibility(View.INVISIBLE);
        progressBar.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            final String error;
            final List<Country> countries;
            if (!hasNetworkConnection()) {
                error = getString(R.string.no_network);
                countries = null;
            } else {
                try {
                    String json = downloadJson(COUNTRIES_URL);
                    countries = parseCountries(json);
                    error = null;
                } catch (IOException e) {
                    countries = null;
                    error = getString(R.string.load_error_io, messageOrClass(e));
                } catch (JSONException e) {
                    countries = null;
                    error = getString(R.string.load_error_parse, messageOrClass(e));
                }
            }

            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                if (error != null) {
                    statusText.setText(error);
                    statusText.setVisibility(View.VISIBLE);
                    countryList.setVisibility(View.INVISIBLE);
                } else {
                    statusText.setVisibility(View.GONE);
                    countryList.setVisibility(View.VISIBLE);
                    adapter.setItems(countries);
                }
            });
        });
    }

    private static String messageOrClass(Exception e) {
        String m = e.getMessage();
        return m != null && !m.isEmpty() ? m : e.getClass().getSimpleName();
    }

    private List<Country> parseCountries(String json) throws JSONException {
        List<Country> list = new ArrayList<>();
        JSONArray arr = new JSONArray(json);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            String common = o.getJSONObject("name").getString("common");
            String capital = formatCapitals(o.optJSONArray("capital"));
            String region = o.optString("region", "—");
            long population = o.optLong("population", 0L);
            list.add(new Country(common, capital, region, population));
        }
        Collections.sort(list, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return list;
    }

    private static String formatCapitals(JSONArray caps) {
        if (caps == null || caps.length() == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try {
            for (int j = 0; j < caps.length(); j++) {
                if (j > 0) {
                    sb.append(", ");
                }
                sb.append(caps.getString(j));
            }
        } catch (JSONException ignored) {
            return "";
        }
        return sb.toString();
    }

    private String downloadJson(String urlString) throws IOException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(20_000);
            conn.setReadTimeout(20_000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code);
            }

            InputStream in = conn.getInputStream();
            return readFully(in);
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

    private boolean hasNetworkConnection() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) {
            return false;
        }
        Network network = cm.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
