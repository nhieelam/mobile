package com.example.intent;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;

import java.util.ArrayList;
import java.util.List;

/**
 * Bài tập 3: theo dõi vị trí thời gian thực và hiển thị thay đổi trên Google Map.
 */
public class MainActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final long LOCATION_INTERVAL_MS = 2_500L;
    private static final long MIN_UPDATE_INTERVAL_MS = 1_000L;
    private static final float INITIAL_ZOOM = 16f;

    private GoogleMap googleMap;
    private FusedLocationProviderClient fusedLocationClient;
    private TextView statusText;

    private Marker deviceMarker;
    private Polyline pathPolyline;
    private final List<LatLng> pathPoints = new ArrayList<>();

    private final LocationCallback locationCallback = new LocationCallback() {
        @Override
        public void onLocationResult(@NonNull LocationResult locationResult) {
            for (Location location : locationResult.getLocations()) {
                applyLocationUpdate(location);
            }
        }
    };

    private final ActivityResultLauncher<String> requestFineLocation = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
                if (Boolean.TRUE.equals(granted)) {
                    applyMyLocationLayer();
                    tryStartRealtimeTracking();
                } else {
                    statusText.setText(R.string.location_permission_denied);
                }
            }
    );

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

        statusText = findViewById(R.id.statusText);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        if (BuildConfig.MAPS_API_KEY == null || BuildConfig.MAPS_API_KEY.isEmpty()) {
            statusText.setText(R.string.maps_api_key_missing);
            return;
        }
        googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);

        if (hasFineLocation()) {
            applyMyLocationLayer();
            tryStartRealtimeTracking();
        } else {
            statusText.setText(R.string.location_permission_rationale);
            requestFineLocation.launch(Manifest.permission.ACCESS_FINE_LOCATION);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        tryStartRealtimeTracking();
    }

    @Override
    protected void onStop() {
        fusedLocationClient.removeLocationUpdates(locationCallback);
        super.onStop();
    }

    private boolean hasFineLocation() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("MissingPermission")
    private void applyMyLocationLayer() {
        if (googleMap == null) {
            return;
        }
        googleMap.setMyLocationEnabled(true);
        googleMap.getUiSettings().setMyLocationButtonEnabled(true);
    }

    @SuppressWarnings("MissingPermission")
    private void tryStartRealtimeTracking() {
        if (googleMap == null || !hasFineLocation()) {
            return;
        }
        fusedLocationClient.removeLocationUpdates(locationCallback);

        LocationRequest request = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                LOCATION_INTERVAL_MS)
                .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL_MS)
                .setWaitForAccurateLocation(false)
                .build();

        fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper());

        statusText.setText(R.string.tracking_started);
    }

    private void applyLocationUpdate(@NonNull Location location) {
        if (googleMap == null) {
            return;
        }

        LatLng latLng = new LatLng(location.getLatitude(), location.getLongitude());
        pathPoints.add(latLng);

        if (deviceMarker == null) {
            deviceMarker = googleMap.addMarker(new MarkerOptions()
                    .position(latLng)
                    .title(getString(R.string.marker_title)));
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, INITIAL_ZOOM));
        } else {
            deviceMarker.setPosition(latLng);
            googleMap.moveCamera(CameraUpdateFactory.newLatLng(latLng));
        }

        if (pathPolyline == null) {
            pathPolyline = googleMap.addPolyline(new PolylineOptions()
                    .addAll(pathPoints)
                    .width(14f)
                    .color(Color.parseColor("#1976D2")));
        } else {
            pathPolyline.setPoints(new ArrayList<>(pathPoints));
        }

        statusText.setText(getString(
                R.string.status_live,
                location.getLatitude(),
                location.getLongitude(),
                pathPoints.size(),
                location.getAccuracy()));
    }
}
