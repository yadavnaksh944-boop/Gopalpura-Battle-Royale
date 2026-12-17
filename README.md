# Real World Battle Royale — Android prototype

This is a starter MVP, not a finished Free Fire-scale game.

## Included
- Android camera preview (CameraX)
- GPS location and OpenStreetMap view
- Switch between camera and map
- Local training-bot markers and simple prototype combat/loot buttons
- Optional WebSocket multiplayer relay server

## Open and run the Android app
1. Install Android Studio (latest stable) and Android SDK 35.
2. Open this folder in Android Studio.
3. Let Gradle sync, then connect an Android phone with USB debugging enabled.
4. Run the `app` configuration and grant Camera and Location permissions.
5. For the map, allow internet access and wait for a GPS fix outdoors.

## Enable online multiplayer (prototype)
1. Install Node.js 18+ on a computer/VPS reachable by the phone.
2. In `server/`, run `npm install` then `npm start`.
3. The server listens on port 8080. For a physical phone, edit the app's default URL in `MainActivity.kt` from `ws://10.0.2.2:8080` to your server's LAN/public address, e.g. `ws://192.168.1.20:8080`.
4. Tap ONLINE. `10.0.2.2` is only the Android emulator's host alias.

For production, use `wss://` with TLS, authentication, server-authoritative movement/combat, rate limits, moderation, and persistent matchmaking. The current relay is an untrusted demo only.

## Important safety and scope
- Combat, loot, and bots are simulated. No real weapons or real-world harm.
- This starter uses GPS/map positioning and a live camera preview; it does not yet render 3D AR enemies anchored to the camera view.
- The bot positions are mock nearby coordinates, not intelligent AI or real opponents.
- GPS accuracy varies. Never walk into roads, private property, restricted areas, or unsafe places while playing. Stop moving before looking at the screen.
- Use a designated safe play area. Avoid collecting or displaying precise player location to other players without consent.


## Gopalpura, Jaipur map configuration
- Initial map view is centered on the Gopalpura area at approximately 26.8750, 75.7825.
- The prototype uses a broad approximate map envelope: latitude 26.8500–26.9000 and longitude 75.7500–75.8150.
- OpenStreetMap tiles provide the real street/building basemap; the map starts zoomed out to show the wider area.
- This is an approximate gameplay viewport, not an official administrative boundary or a guarantee that every street/landmark is inside Gopalpura. Confirm and adjust the bounds after field testing.
