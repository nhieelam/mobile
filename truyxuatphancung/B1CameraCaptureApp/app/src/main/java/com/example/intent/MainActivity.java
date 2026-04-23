package com.example.intent;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Mở camera, chụp ảnh, lưu vào bộ nhớ ứng dụng (Pictures), hiển thị và thông báo kết quả.
 */
public class MainActivity extends AppCompatActivity {

    private ImageView imagePreview;
    private TextView statusText;
    private MaterialButton btnCapture;
    private Uri photoUri;
    private File currentPhotoFile;

    private final ActivityResultLauncher<String> requestCameraPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (Boolean.TRUE.equals(isGranted)) {
                    openCamera();
                } else {
                    setStatusError(getString(R.string.camera_permission_required));
                    Toast.makeText(this, R.string.camera_permission_required, Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<Uri> takePicture =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success)
                        && currentPhotoFile != null
                        && currentPhotoFile.isFile()
                        && currentPhotoFile.length() > 0L) {
                    onPhotoSavedOk();
                } else {
                    onPhotoFailed(Boolean.TRUE.equals(success));
                }
            });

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

        imagePreview = findViewById(R.id.image_preview);
        statusText = findViewById(R.id.statusText);
        btnCapture = findViewById(R.id.btn_capture);
        btnCapture.setOnClickListener(v -> ensureCameraAndOpen());
    }

    private void ensureCameraAndOpen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA);
        }
    }

    private void openCamera() {
        try {
            currentPhotoFile = createImageFile();
        } catch (IOException e) {
            setStatusError(getString(R.string.error_creating_file));
            Toast.makeText(this, R.string.error_creating_file, Toast.LENGTH_LONG).show();
            return;
        }
        photoUri = FileProvider.getUriForFile(
                this,
                getPackageName() + ".fileprovider",
                currentPhotoFile
        );
        takePicture.launch(photoUri);
    }

    private void onPhotoSavedOk() {
        // Hiển thị ảnh ngay
        imagePreview.setImageURI(null);
        imagePreview.setImageURI(photoUri);

        String path = currentPhotoFile.getAbsolutePath();
        setStatusSuccess(getString(R.string.saved_to, path));

        // Để album / trình xem ảnh có thể thấy tệp (một số máy cần quét lại)
        MediaScannerConnection.scanFile(
                this,
                new String[]{path},
                new String[]{"image/jpeg"},
                null
        );

        Toast.makeText(this, R.string.save_success, Toast.LENGTH_SHORT).show();
    }

    private void onPhotoFailed(boolean cameraReportedSuccess) {
        if (cameraReportedSuccess) {
            setStatusError(getString(R.string.save_error_empty));
            Toast.makeText(this, R.string.save_error_empty, Toast.LENGTH_LONG).show();
        } else {
            setStatusNeutral(getString(R.string.capture_cancelled));
            Toast.makeText(this, R.string.capture_cancelled, Toast.LENGTH_SHORT).show();
        }
    }

    private void setStatusSuccess(String detail) {
        statusText.setTextColor(Color.parseColor("#1B5E20"));
        statusText.setText(getString(R.string.save_success) + "\n" + detail);
    }

    private void setStatusError(String msg) {
        statusText.setTextColor(Color.parseColor("#B71C1C"));
        statusText.setText(msg);
    }

    private void setStatusNeutral(String msg) {
        statusText.setTextColor(Color.parseColor("#555555"));
        statusText.setText(msg);
    }

    @NonNull
    private File createImageFile() throws IOException {
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (storageDir == null) {
            throw new IOException("storage null");
        }
        if (!storageDir.isDirectory() && !storageDir.mkdirs()) {
            throw new IOException("mkdirs failed");
        }
        String time = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File out = new File(storageDir, "IMG_" + time + ".jpg");
        if (!out.createNewFile() && !out.exists()) {
            throw new IOException("create file failed");
        }
        return out;
    }
}
