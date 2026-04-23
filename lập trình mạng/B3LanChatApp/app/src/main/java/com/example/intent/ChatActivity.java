package com.example.intent;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Một màn hình dùng cho cả chế độ {@linkplain #startServerMode(Context)} Server}
 * và {@linkplain #startClientMode(Context)} Client}: socket TCP, mỗi dòng tin nhắn một dòng.
 */
public class ChatActivity extends AppCompatActivity {

    public static final String EXTRA_IS_SERVER = "extra_is_server";

    private static final int PORT = 8888;

    private final List<String> lines = new ArrayList<>();
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private volatile boolean active = true;
    private ServerSocket serverSocket;
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private boolean connected;

    private TextView txtStatus;
    private android.view.View panelClientView;
    private EditText etHost;
    private Button btnConnect;
    private ListView listMessages;
    private EditText etMessage;
    private Button btnSend;

    private ArrayAdapter<String> adapter;
    private boolean isServer;

    public static void startServerMode(Context context) {
        Intent i = new Intent(context, ChatActivity.class);
        i.putExtra(EXTRA_IS_SERVER, true);
        context.startActivity(i);
    }

    public static void startClientMode(Context context) {
        Intent i = new Intent(context, ChatActivity.class);
        i.putExtra(EXTRA_IS_SERVER, false);
        context.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_chat);
        isServer = getIntent().getBooleanExtra(EXTRA_IS_SERVER, true);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        txtStatus = findViewById(R.id.txt_status);
        panelClientView = findViewById(R.id.panel_client);
        etHost = findViewById(R.id.et_host);
        btnConnect = findViewById(R.id.btn_connect);
        listMessages = findViewById(R.id.list_messages);
        etMessage = findViewById(R.id.et_message);
        btnSend = findViewById(R.id.btn_send);

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, lines);
        listMessages.setAdapter(adapter);

        if (isServer) {
            panelClientView.setVisibility(android.view.View.GONE);
            startServer();
        } else {
            panelClientView.setVisibility(android.view.View.VISIBLE);
            txtStatus.setText(R.string.status_client_enter_ip);
        }

        btnConnect.setOnClickListener(v -> connectClient());
        btnSend.setOnClickListener(v -> sendMessage());
    }

    private void startServer() {
        txtStatus.setText(R.string.status_server_starting);
        executor.execute(() -> {
            try {
                serverSocket = new ServerSocket();
                serverSocket.setReuseAddress(true);
                serverSocket.bind(new InetSocketAddress(PORT));
                String ip = getLanIpv4();
                postStatus(getString(R.string.status_server_listening, ip, PORT));
                Socket client = serverSocket.accept();
                if (!active) {
                    client.close();
                    return;
                }
                setupSocket(client, true);
            } catch (Exception e) {
                if (active) {
                    postError(getString(R.string.error_server, e.getMessage() != null ? e.getMessage() : ""));
                }
            }
        });
    }

    private void connectClient() {
        String host = etHost.getText() != null ? etHost.getText().toString().trim() : "";
        if (TextUtils.isEmpty(host)) {
            Toast.makeText(this, R.string.toast_ip_required, Toast.LENGTH_SHORT).show();
            return;
        }
        btnConnect.setEnabled(false);
        txtStatus.setText(R.string.status_connecting);
        executor.execute(() -> {
            try {
                Socket s = new Socket();
                s.connect(new InetSocketAddress(host, PORT), 15_000);
                if (!active) {
                    s.close();
                    return;
                }
                setupSocket(s, false);
            } catch (Exception e) {
                mainHandler.post(() -> {
                    btnConnect.setEnabled(true);
                    if (active) {
                        Toast.makeText(this, getString(R.string.error_connect, e.getMessage() != null ? e.getMessage() : ""), Toast.LENGTH_LONG).show();
                        txtStatus.setText(R.string.status_client_enter_ip);
                    }
                });
            }
        });
    }

    private void setupSocket(Socket s, boolean asServer) {
        try {
            socket = s;
            reader = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            writer = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
            connected = true;
        } catch (Exception e) {
            mainHandler.post(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
            closeSocketQuietly(s);
            return;
        }
        mainHandler.post(() -> {
            if (!active) {
                return;
            }
            if (!isServer) {
                txtStatus.setText(R.string.status_connected);
            } else {
                String ip = getLanIpv4();
                txtStatus.setText(getString(R.string.status_server_connected, ip, PORT));
            }
            btnConnect.setEnabled(false);
            etHost.setEnabled(false);
            btnSend.setEnabled(true);
        });
        executor.execute(this::readLoop);
    }

    private void readLoop() {
        try {
            String line;
            while (active && reader != null && (line = reader.readLine()) != null) {
                if (active) {
                    addLine(getString(R.string.label_peer) + " " + line);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (active) {
                mainHandler.post(this::onDisconnected);
            }
        }
    }

    private void onDisconnected() {
        if (!active) {
            return;
        }
        connected = false;
        btnSend.setEnabled(false);
        if (isServer) {
            txtStatus.setText(R.string.status_peer_left);
        } else {
            txtStatus.setText(R.string.status_disconnected);
            btnConnect.setEnabled(true);
            etHost.setEnabled(true);
        }
    }

    private void sendMessage() {
        if (!connected || writer == null) {
            return;
        }
        String text = etMessage.getText() != null ? etMessage.getText().toString().trim() : "";
        if (TextUtils.isEmpty(text)) {
            return;
        }
        executor.execute(() -> {
            try {
                writer.println(text);
                writer.flush();
            } catch (Exception e) {
                mainHandler.post(() -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
        addLine(getString(R.string.label_self) + " " + text);
        etMessage.setText("");
    }

    private void addLine(String s) {
        mainHandler.post(() -> {
            lines.add(s);
            adapter.notifyDataSetChanged();
            if (lines.size() > 0) {
                listMessages.setSelection(lines.size() - 1);
            }
        });
    }

    private void postStatus(String s) {
        mainHandler.post(() -> {
            if (active) {
                txtStatus.setText(s);
            }
        });
    }

    private void postError(String s) {
        mainHandler.post(() -> {
            if (active) {
                txtStatus.setText(s);
                Toast.makeText(this, s, Toast.LENGTH_LONG).show();
            }
        });
    }

    private static void closeSocketQuietly(Socket s) {
        try {
            s.close();
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        active = false;
        connected = false;
        try {
            if (reader != null) {
                reader.close();
            }
        } catch (Exception ignored) {
        }
        if (writer != null) {
            writer.close();
        }
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (Exception ignored) {
        }
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (Exception ignored) {
        }
        executor.shutdownNow();
        super.onDestroy();
    }

    /**
     * Địa chỉ IPv4 trên mạng LAN (không phải loopback), dùng hiển thị cho bên server.
     */
    private String getLanIpv4() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!a.isLoopbackAddress() && a instanceof Inet4Address) {
                        return a.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "0.0.0.0";
    }
}
