package com.hofra.app.map;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.LocationServices;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.hofra.app.BuildConfig;
import com.hofra.app.R;
import com.hofra.app.core.Fs;
import com.hofra.app.core.Session;
import com.hofra.app.core.ui.BaseActivity;
import com.hofra.app.nearby.DistanceFormatter;
import com.hofra.app.nearby.NearbyTicket;
import com.hofra.app.nearby.NearbyTicketFilter;
import com.hofra.app.nearby.TicketRecord;
import com.hofra.app.report.TicketStatus;
import com.hofra.app.ticket.Ticket;
import com.hofra.app.ticket.TicketDetailActivity;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

/**
 * US-14 citizen potholes map and US-16 construction-worker repair map, on OpenStreetMap (osmdroid,
 * no API key). Workers only see approved and funded tickets of their owner, plus repairs they started.
 */
public class MapActivity extends BaseActivity {

    public static final String EXTRA_MODE = "mode";
    public static final int MODE_CITIZEN = 0, MODE_WORKER = 1;
    private static final GeoPoint TUNIS = new GeoPoint(36.8065, 10.1815);

    private MapView map;
    private int mode;
    private ListenerRegistration listener;
    private Drawable pinIcon;
    private Marker meMarker;
    private boolean countShown, nearCountShown;
    private GeoPoint here;                                   // last known position of the user
    private com.google.firebase.firestore.QuerySnapshot lastSnap;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!requireSession()) return;
        // Tell osmdroid where to cache tiles; otherwise it scans every storage volume on the UI thread (freeze).
        org.osmdroid.config.IConfigurationProvider cfg = Configuration.getInstance();
        cfg.setUserAgentValue(BuildConfig.APPLICATION_ID + "/" + BuildConfig.VERSION_NAME);
        java.io.File base = new java.io.File(getCacheDir(), "osmdroid");
        cfg.setOsmdroidBasePath(base);
        cfg.setOsmdroidTileCache(new java.io.File(base, "tiles"));
        setContentView(R.layout.activity_map);
        mode = getIntent().getIntExtra(EXTRA_MODE, MODE_CITIZEN);
        ((TextView) findViewById(R.id.title_text)).setText(mode == MODE_WORKER ? R.string.tile_repair_map : R.string.tile_map);
        map = findViewById(R.id.map);
        map.setTileSource(TileSourceFactory.MAPNIK);
        map.setMultiTouchControls(true);
        map.getController().setZoom(13.0);
        map.getController().setCenter(TUNIS);
        pinIcon = scaledPin(34, 42);
        ((TextView) findViewById(R.id.locate_label)).setText(R.string.locate_me);
        findViewById(R.id.locate_button).setOnClickListener(v -> centerOnMe());
        centerOnMe();
    }

    /** The HOFRA logo pin, sized in dp, used as the pothole marker. */
    private Drawable scaledPin(int wDp, int hDp) {
        float d = getResources().getDisplayMetrics().density;
        Bitmap src = BitmapFactory.decodeResource(getResources(), R.drawable.hofra_pin);
        return new BitmapDrawable(getResources(), Bitmap.createScaledBitmap(src, (int) (wDp * d), (int) (hDp * d), true));
    }

    @SuppressLint("MissingPermission")
    private void centerOnMe() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return;
        LocationServices.getFusedLocationProviderClient(this).getLastLocation().addOnSuccessListener(this, loc -> {
            if (loc == null) return;
            here = new GeoPoint(loc.getLatitude(), loc.getLongitude());
            if (meMarker == null) {
                meMarker = new Marker(map);
                meMarker.setTitle(getString(R.string.you_are_here));
                meMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
                meMarker.setIcon(androidx.core.content.ContextCompat.getDrawable(this, R.drawable.ic_me_dot));
                meMarker.setInfoWindow(null);
            }
            meMarker.setPosition(here);
            if (!map.getOverlays().contains(meMarker)) map.getOverlays().add(meMarker);
            map.getController().animateTo(here, mode == MODE_CITIZEN ? 14.0 : 16.0, 600L);
            if (lastSnap != null) render(lastSnap);           // now we can keep only potholes near the user
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        map.onResume();
        Query q = mode == MODE_WORKER
                ? FirebaseFirestore.getInstance().collection(Fs.TICKETS).whereEqualTo(Fs.OWNER_ID, Session.profile().ownerId)
                : FirebaseFirestore.getInstance().collection(Fs.TICKETS).limit(500);
        listener = q.addSnapshotListener(this, (snap, e) -> {
            if (snap == null) return;
            lastSnap = snap;
            render(snap);
        });
    }

    /** Draws the pins. Citizens see open potholes within 5 km of them (US-14), nearest first. */
    private void render(com.google.firebase.firestore.QuerySnapshot snap) {
        map.getOverlays().clear();
        if (meMarker != null) map.getOverlays().add(meMarker);
        java.util.Map<String, Ticket> byId = new java.util.HashMap<>();
        java.util.List<TicketRecord> records = new java.util.ArrayList<>();
        snap.forEach(d -> {
            Ticket t = Ticket.from(d);
            if (!visible(t)) return;
            byId.put(t.id, t);
            records.add(new TicketRecord(t.id, t.latitude, t.longitude, t.status.name()));
        });
        boolean nearMe = mode == MODE_CITIZEN && here != null;
        java.util.List<NearbyTicket> shown = nearMe
                ? NearbyTicketFilter.filterAndSort(records, here.getLatitude(), here.getLongitude())
                : null;
        int count = 0;
        if (shown != null) {
            for (NearbyTicket n : shown) { addPin(byId.get(n.id), DistanceFormatter.format(n.distanceMeters)); count++; }
        } else {
            for (Ticket t : byId.values()) { addPin(t, null); count++; }
        }
        map.invalidate();
        // One count message, plus one more the first time the 5 km filter applies.
        if (!countShown || (nearMe && !nearCountShown)) {
            countShown = true;
            nearCountShown = nearMe;
            toast(nearMe ? getString(R.string.map_count_near, count) : getString(R.string.map_count, count));
        }
    }

    private void addPin(Ticket t, String distance) {
        Marker m = new Marker(map);
        m.setPosition(new GeoPoint(t.latitude, t.longitude));
        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        m.setIcon(pinIcon);
        m.setTitle(getString(com.hofra.app.ticket.StatusUi.label(t.status)));
        m.setSnippet(distance == null ? getString(R.string.ticket_title, t.reportCount) : distance);
        m.setOnMarkerClickListener((mk, mv) -> {
            startActivity(new Intent(this, TicketDetailActivity.class).putExtra(TicketDetailActivity.EXTRA_ID, t.id));
            return true;
        });
        map.getOverlays().add(m);
    }
    private boolean visible(Ticket t) {
        if (mode == MODE_WORKER) {
            return (t.status == TicketStatus.APPROVED && t.isFullyFunded())
                    || (t.status == TicketStatus.IN_REPAIR && Session.uid().equals(t.workerId));
        }
        return t.status.isOpen();
    }

    @Override
    protected void onPause() {
        if (listener != null) listener.remove();
        map.onPause();
        super.onPause();
    }
}
