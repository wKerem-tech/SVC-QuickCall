# SVC QuickCall

SVC QuickCall is a Fabric server-and-client mod for Minecraft Java 1.21.11 that adds private, instant one-to-one calls using the Simple Voice Chat API.

## Features

- Call signaling without chat commands or user-entered passwords.
- Client-side Do Not Disturb preference, synchronized with the server.
- Settings screen for DND, incoming HUD notifications, and ringtone preference.
- Server-side pending request timeout and active-call tracking by player UUID.
- Private, hidden, isolated Simple Voice Chat groups with random UUIDs.
- Previous voice group restoration when a call ends or a participant disconnects.
- V-menu buttons (via Fabric screen events) and a lightweight player picker.
- Looping ringtone for incoming calls (bundled default; players can pick their own MP3 in the settings screen, which is copied to `config/svc-quickcall-ringtone.mp3`).
- Incoming-call HUD notification with Y (accept) / N (decline) keyboard actions.

## Server options: Fabric **or** Paper

Clients always use the Fabric mod (`svc-quickcall-*.jar` in `mods`). The server side can be either:

| Server | What to install |
| --- | --- |
| Fabric server | the same `svc-quickcall-*.jar` in `mods`, plus Fabric API and Simple Voice Chat |
| Paper server | `svc-quickcall-paper-*.jar` (built from `paper/`) in `plugins`, plus the Simple Voice Chat plugin |

Both server variants speak the same packets (`svc-quickcall:*` channels), so one client jar works with either.
Build the Paper plugin with `cd paper && gradle build`; the jar is written to `paper/build/libs/`.

On Paper the server does not announce the channels the Fabric way, so the client simply sends its packets
(its DND state on join doubles as the "I have QuickCall" signal) instead of checking `canSend`.

## Requirements

- Minecraft Java **1.21.11**
- Java **21**
- Fabric Loader
- Fabric API `0.141.1+1.21.11` or a compatible newer build
- Simple Voice Chat with an API-compatible version (API `2.6.x`)
- Install this mod on **both clients and the Fabric server**.

Simple Voice Chat must itself be installed and configured. Its UDP voice port (normally `24454/UDP`) must be reachable. SVC QuickCall does not relay voice packets; it uses SVC's own private-group audio transport.

## GitHub Actions

The repository includes `.github/workflows/build.yml`. It runs on pushes, pull requests, and manual dispatches. It installs Java 21, runs the Gradle build, and uploads the built JAR as a workflow artifact.

To download it after pushing:
1. Open the repository's **Actions** tab.
2. Select **Build SVC QuickCall**.
3. Open the latest successful run.
4. Download the `svc-quickcall-<commit>` artifact.

## Build

1. Install a Java 21 JDK.
2. Open this directory in IntelliJ IDEA or another Gradle-capable IDE.
3. Run:

   ```sh
   gradle build
   ```

4. The mod jar is written to `build/libs/`.

The project uses Fabric Loom and includes Max Henkel's official Maven repository:
`https://maven.maxhenkel.de/repository/public`

## Install

- Put the built `svc-quickcall-*.jar` in the `mods` folder on the server.
- Put the same jar in the `mods` folder for every player who wants to use calls.
- Install Fabric API and Simple Voice Chat on the server and clients.
- Restart the server and clients.

## Notes / compatibility

The server is authoritative for DND, requests, timeouts, and call membership. It stores UUIDs rather than retaining `ServerPlayerEntity` objects. SVC API connection objects are fetched when needed and are not retained.

The incoming-call notification currently uses Y/N hotkeys rather than mouse-clickable HUD buttons. The player picker currently lists names (skin-head rendering is not yet implemented). The V-menu buttons are attached to SVC's internal `de.maxhenkel.voicechat.gui.VoiceChatScreen` class by name. This is not a stable public API, so a future SVC UI refactor may require updating it. The rest of the integration uses the public SVC plugin API.

The code is a starter implementation for the requested feature set. Verify it against the exact Fabric Loader, Fabric API, and Simple Voice Chat jars used by your server before publishing a release. SVC's internal GUI can change independently of the public API.
