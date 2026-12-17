package com.example.realworldbattle

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import okhttp3.*
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var root: FrameLayout
    private lateinit var preview: PreviewView
    private lateinit var map: MapView
    private lateinit var hud: TextView
    private lateinit var status: TextView
    // Approximate Gopalpura, Jaipur play-area center. The basemap is live OpenStreetMap.
    private var lat = 26.8735
    private var lon = 75.7825
    // Broad Gopalpura-area envelope (approximate, not an official locality boundary).
    private val areaSouth = 26.8500
    private val areaNorth = 26.9000
    private val areaWest = 75.7500
    private val areaEast = 75.8150
    private var hp = 100
    private var kills = 0
    private var cameraMode = true
    private var online = false
    private val bots = mutableListOf<Pair<Double, Double>>()
    private val client = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
    private var socket: WebSocket? = null
    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { startFeatures() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().userAgentValue = packageName
        buildUi()
        askPermissions.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    private fun buildUi() {
        root = FrameLayout(this).apply { setBackgroundColor(0xFF101820.toInt()) }
        preview = PreviewView(this)
        map = MapView(this).apply { setTileSource(TileSourceFactory.MAPNIK); setMultiTouchControls(true); visibility = View.GONE }
        root.addView(preview, FrameLayout.LayoutParams(-1, -1))
        root.addView(map, FrameLayout.LayoutParams(-1, -1))
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 24, 18, 18) }
        hud = TextView(this).apply { text = "REAL WORLD BATTLE  •  HP 100  •  KILLS 0"; setTextColor(-1); textSize = 16f; setPadding(12,12,12,12); setBackgroundColor(0xAA101820.toInt()) }
        status = TextView(this).apply { text = "Preparing your world…"; setTextColor(-1); textSize = 13f; setPadding(12,8,12,8) }
        panel.addView(hud); panel.addView(status)
        val top = FrameLayout.LayoutParams(-1, -2, Gravity.TOP)
        root.addView(panel, top)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(8,8,8,20) }
        fun button(label: String, action: () -> Unit) {
            val b = Button(this).apply { text = label; textSize = 11f; setOnClickListener { action() } }
            controls.addView(b, LinearLayout.LayoutParams(0, 58, 1f))
        }
        button("MAP / CAMERA") { toggleView() }
        button("SCAN") { scanForLoot() }
        button("FIRE") { fire() }
        button("HEAL") { hp = (hp + 25).coerceAtMost(100); updateHud() }
        button("ONLINE") { connectOnline() }
        root.addView(controls, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
    }

    private fun startFeatures() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) startLocation()
        else status.text = "Location permission needed for GPS map. You can still try camera mode."
        spawnBots()
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val request = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
            try { provider.unbindAll(); provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, request) }
            catch (e: Exception) { status.text = "Camera unavailable: ${e.message}" }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun startLocation() {
        LocationServices.getFusedLocationProviderClient(this).lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                lat = loc.latitude; lon = loc.longitude
                centerMap()
                status.text = if (lat in areaSouth..areaNorth && lon in areaWest..areaEast)
                    "GPS ready • Inside Gopalpura game area • Offline bots active"
                else "GPS ready • Outside Gopalpura game area • Explore safely; match play is limited to the selected area"
            }
            else status.text = "Waiting for GPS fix…"
        }
    }

    private fun centerMap() {
        // Keep the initial view centered on the full Gopalpura play area.
        // Players can zoom in to street level; map tiles come from OpenStreetMap.
        map.controller.setZoom(14.0)
        map.controller.setCenter(GeoPoint((areaSouth + areaNorth) / 2.0, (areaWest + areaEast) / 2.0))
        map.overlays.clear()
        val player = Marker(map).apply { position = GeoPoint(lat, lon); title = "YOU"; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM) }
        map.overlays.add(player)
        bots.forEachIndexed { i, p ->
            // Demo bot pins are only shown inside the configured Gopalpura play-area envelope.
            if (p.first in areaSouth..areaNorth && p.second in areaWest..areaEast) {
                map.overlays.add(Marker(map).apply { position = GeoPoint(p.first,p.second); title = "Training bot ${i+1}" })
            }
        }
        map.invalidate()
    }

    private fun toggleView() {
        cameraMode = !cameraMode
        preview.visibility = if (cameraMode) View.VISIBLE else View.GONE
        map.visibility = if (cameraMode) View.GONE else View.VISIBLE
        if (!cameraMode) centerMap()
    }

    private fun spawnBots() {
        bots.clear()
        repeat(5) {
            val dLat = (Random.nextDouble(-0.0012, 0.0012))
            val dLon = (Random.nextDouble(-0.0012, 0.0012))
            val botLat = (lat + dLat).coerceIn(areaSouth, areaNorth)
            val botLon = (lon + dLon).coerceIn(areaWest, areaEast)
            bots.add(Pair(botLat, botLon))
        }
        if (::map.isInitialized && map.visibility == View.VISIBLE) centerMap()
    }

    private fun scanForLoot() {
        val loot = listOf("Medkit", "Ammo pack", "Shield cell", "Supply crate").random()
        status.text = "SCAN COMPLETE • Found virtual $loot nearby. (Prototype loot)"
        if (loot == "Medkit") hp = (hp + 15).coerceAtMost(100)
        updateHud()
    }

    private fun fire() {
        if (bots.isEmpty()) spawnBots()
        kills++
        if (kills % 3 == 0) hp = (hp - 10).coerceAtLeast(10)
        status.text = "TAG! Training target hit. Combat is simulated; no real weapons."
        updateHud()
        if (map.visibility == View.VISIBLE) centerMap()
    }

    private fun updateHud() { hud.text = "REAL WORLD BATTLE  •  HP $hp  •  KILLS $kills" }

    private fun connectOnline() {
        if (online) { socket?.close(1000, "Leaving"); online = false; status.text = "Offline mode • Bots active"; return }
        val url = getSharedPreferences("game", MODE_PRIVATE).getString("server", "ws://10.0.2.2:8080")!!
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                online = true
                runOnUiThread { status.text = "Connected to multiplayer server • Room: public" }
                webSocket.send(JSONObject().put("type","join").put("lat",lat).put("lon",lon).toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                runOnUiThread { status.text = "ONLINE • ${text.take(100)}" }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                online = false
                runOnUiThread { status.text = "Online server not connected. Offline bots still work. Start server from /server." }
            }
        })
    }

    override fun onResume() { super.onResume(); if (::map.isInitialized) map.onResume() }
    override fun onPause() { if (::map.isInitialized) map.onPause(); super.onPause() }
    override fun onDestroy() { socket?.close(1000, "App closed"); super.onDestroy() }
}
