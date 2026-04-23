package com.example.intent;

import android.os.Bundle;
import android.widget.Button;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Bài 6: Chọn vai trò — máy chủ (TCP listen) hoặc máy khách (kết nối tới IP đối phương).
 */
public class MainActivity extends AppCompatActivity {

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

        Button btnServer = findViewById(R.id.btn_server);
        Button btnClient = findViewById(R.id.btn_client);
        btnServer.setOnClickListener(v -> ChatActivity.startServerMode(this));
        btnClient.setOnClickListener(v -> ChatActivity.startClientMode(this));
    }
}
