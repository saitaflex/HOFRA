package com.hofra.app.nearby;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.hofra.app.R;

import java.util.Collections;
import java.util.List;

/**
 * Displays nearby pothole reports within 5 km as status-colored markers on Google Maps.
 * Reuses {@link NearbyTicketsPresenter} and the SCRUM-77 permission/location/service flow.
 */
public class NearbyMapActivity extends AppCompatActivity
        implements NearbyTicketsPresenter.View, OnMapReadyCallback {

    private static final double SEARCH_RADIUS_METERS = 5000.0;
    private static final float INITIAL_ZOOM = 12.5f;
    private static final String MAPS_META_KEY = "com.google.android.geo.API_KEY";
    private static final String TAG_MAP_FRAGMENT = "nearby_support_map";

    private ProgressBar progressBar;
    private View stateCard;
    private TextView stateMessage;
    private Button retryButton;
    private Button refreshButton;

    private NearbyTicketsPresenter presenter;
    private FusedLocationProviderClient fusedLocationClient;
    private CancellationTokenSource locationCancel;

    private GoogleMap googleMap;
    private BitmapDescriptor greyPinIcon;
    private boolean hasUserLocation;
    private double userLat;
    private double userLng;
    private boolean shouldCenterCamera;
    private List<MapMarkerSpec> latestMarkers = Collections.emptyList();

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (hasLocationPermission()) {
                    fetchLocationAndLoad();
                } else {
                    presenter.onPermissionDenied();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nearby_map);
        setTitle(R.string.map_screen_title);

        progressBar = findViewById(R.id.map_progress);
        stateCard = findViewById(R.id.map_state_card);
        stateMessage = findViewById(R.id.map_state_message);
        retryButton = findViewById(R.id.map_retry_button);
        refreshButton = findViewById(R.id.map_refresh_button);

        if (!hasMapsApiKey()) {
            showMissingApiKeyState();
            return;
        }

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentByTag(TAG_MAP_FRAGMENT);
        if (mapFragment == null) {
            mapFragment = SupportMapFragment.newInstance();
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.map_container, mapFragment, TAG_MAP_FRAGMENT)
                    .commit();
        }
        mapFragment.getMapAsync(this);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        presenter = new NearbyTicketsPresenter(new FirestoreNearbyTicketsGateway(), this);

        refreshButton.setOnClickListener(v -> startNearbyLoad());
        retryButton.setOnClickListener(v -> startNearbyLoad());
        startNearbyLoad();
    }

    @Override
    protected void onDestroy() {
        if (locationCancel != null) {
            locationCancel.cancel();
        }
        super.onDestroy();
    }

    private boolean hasMapsApiKey() {
        try {
            ApplicationInfo appInfo = getPackageManager()
                    .getApplicationInfo(getPackageName(), PackageManager.GET_META_DATA);
            if (appInfo.metaData == null) {
                return false;
            }
            String key = appInfo.metaData.getString(MAPS_META_KEY);
            return key != null && !key.trim().isEmpty() && !key.contains("${");
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void showMissingApiKeyState() {
        refreshButton.setVisibility(View.GONE);
        progressBar.setVisibility(View.GONE);
        stateCard.setVisibility(View.VISIBLE);
        stateMessage.setText(R.string.map_error_missing_api_key);
        retryButton.setVisibility(View.GONE);
    }

    private void startNearbyLoad() {
        if (hasLocationPermission()) {
            fetchLocationAndLoad();
        } else {
            presenter.onLoading();
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    private void fetchLocationAndLoad() {
        presenter.onLoading();
        if (locationCancel != null) {
            locationCancel.cancel();
        }
        locationCancel = new CancellationTokenSource();

        fusedLocationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY, locationCancel.getToken())
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        onUserLocationResolved(location.getLatitude(), location.getLongitude());
                    } else {
                        fallbackToLastLocation();
                    }
                })
                .addOnFailureListener(this, e -> fallbackToLastLocation());
    }

    @SuppressLint("MissingPermission")
    private void fallbackToLastLocation() {
        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        onUserLocationResolved(location.getLatitude(), location.getLongitude());
                    } else {
                        presenter.onLocationUnavailable();
                    }
                })
                .addOnFailureListener(this, e -> presenter.onLocationUnavailable());
    }

    private void onUserLocationResolved(double lat, double lng) {
        userLat = lat;
        userLng = lng;
        hasUserLocation = true;
        shouldCenterCamera = true;
        renderMapOverlays();
        presenter.loadForLocation(lat, lng);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;
        map.getUiSettings().setZoomControlsEnabled(true);
        renderMapOverlays();
    }

    @Override
    public void render(NearbyTicketsUiState state) {
        switch (state.status) {
            case LOADING:
                progressBar.setVisibility(View.VISIBLE);
                stateCard.setVisibility(View.GONE);
                break;

            case CONTENT:
                progressBar.setVisibility(View.GONE);
                stateCard.setVisibility(View.GONE);
                latestMarkers = NearbyMapMarkerMapper.toMarkers(state.items);
                renderMapOverlays();
                break;

            case EMPTY:
                progressBar.setVisibility(View.GONE);
                latestMarkers = Collections.emptyList();
                renderMapOverlays();
                stateCard.setVisibility(View.VISIBLE);
                stateMessage.setText(R.string.nearby_empty);
                retryButton.setVisibility(View.VISIBLE);
                break;

            case ERROR:
                progressBar.setVisibility(View.GONE);
                latestMarkers = Collections.emptyList();
                renderMapOverlays();
                stateCard.setVisibility(View.VISIBLE);
                stateMessage.setText(resolveErrorMessage(state));
                retryButton.setVisibility(View.VISIBLE);
                break;
        }
    }

    @SuppressLint("MissingPermission")
    private void renderMapOverlays() {
        if (googleMap == null) {
            return;
        }
        googleMap.clear();

        if (hasLocationPermission()) {
            googleMap.setMyLocationEnabled(true);
            googleMap.getUiSettings().setMyLocationButtonEnabled(true);
        }

        if (hasUserLocation) {
            LatLng center = new LatLng(userLat, userLng);
            googleMap.addCircle(new CircleOptions()
                    .center(center)
                    .radius(SEARCH_RADIUS_METERS)
                    .strokeWidth(4f)
                    .strokeColor(0xFF1976D2)
                    .fillColor(0x221976D2));
            if (shouldCenterCamera) {
                shouldCenterCamera = false;
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(center, INITIAL_ZOOM));
            }
        }

        for (MapMarkerSpec spec : latestMarkers) {
            String title = getString(R.string.nearby_ticket_id_format, spec.ticketId);
            String snippet = getString(
                    R.string.map_marker_snippet_format,
                    resolveStatusLabel(spec.statusKind),
                    spec.formattedDistance);
            googleMap.addMarker(new MarkerOptions()
                    .position(new LatLng(spec.latitude, spec.longitude))
                    .title(title)
                    .snippet(snippet)
                    .icon(resolveMarkerIcon(spec)));
        }
    }

    private BitmapDescriptor resolveMarkerIcon(MapMarkerSpec spec) {
        if (spec.pinColor == TicketPinStyle.PinColor.GREY) {
            if (greyPinIcon == null) {
                greyPinIcon = createGreyPinIcon();
            }
            return greyPinIcon;
        }
        return BitmapDescriptorFactory.defaultMarker(spec.hue);
    }

    private BitmapDescriptor createGreyPinIcon() {
        int sizePx = Math.round(28f * getResources().getDisplayMetrics().density);
        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float radius = sizePx / 2f;

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(0xFF757575);
        canvas.drawCircle(radius, radius, radius - 3f, fill);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(4f);
        stroke.setColor(0xFFFFFFFF);
        canvas.drawCircle(radius, radius, radius - 3f, stroke);

        return BitmapDescriptorFactory.fromBitmap(bitmap);
    }

    private String resolveStatusLabel(TicketPinStyle.StatusKind kind) {
        switch (kind) {
            case PENDING:
                return getString(R.string.status_pending);
            case APPROVED:
                return getString(R.string.status_approved);
            case REJECTED:
                return getString(R.string.status_rejected);
            case IN_REPAIR:
                return getString(R.string.status_in_repair);
            case FIXED:
                return getString(R.string.status_fixed);
            case UNKNOWN:
            default:
                return getString(R.string.status_unknown);
        }
    }

    private String resolveErrorMessage(NearbyTicketsUiState state) {
        switch (state.errorType) {
            case PERMISSION_DENIED:
                return getString(R.string.nearby_error_permission);
            case LOCATION_UNAVAILABLE:
                return getString(R.string.nearby_error_location);
            case SERVICE_ERROR:
            default:
                if (state.errorDetail != null && !state.errorDetail.trim().isEmpty()) {
                    return getString(R.string.nearby_error_service_detail, state.errorDetail);
                }
                return getString(R.string.nearby_error_service);
        }
    }
}
