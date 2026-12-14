🌟 Overview

SVC QuickCall is an ultra-lightweight, 100% client-side Fabric add-on for Simple Voice Chat. Tired of tabbing out to Discord just to talk privately with a friend on a large SMP or minigame server? Open the QuickCall menu, pick an online friend who uses the mod, and start ringing in 2–3 clicks—even if the server doesn't have the mod installed!

✨ Key Features

• 🌐 Works on Any Server: Fully client-side architecture. As long as both you and your friend have the mod installed, you can call each other on any multiplayer server. • ⚡ 2–3 Click Calling: Zero chat commands, zero room passwords. Just pick a player and call. • 🔕 Do Not Disturb (DND): Busy building, mining, or recording? Toggle DND with one click to automatically block incoming calls. • 🎵 Custom Ringtones: Comes with a built-in default ringtone, or upload your own custom .mp3 directly in the settings menu (saved to config/svc-quickcall-ringtone.mp3). • ⌨️ Instant HUD Controls: Clean incoming-call HUD popup with quick Y (Accept) and N (Decline) hotkeys. • 🪶 Feather-Light Performance: Built specifically to stay out of your way with zero FPS impact.

🔒 Network & Privacy Disclosure

To allow players to discover and call each other across servers without requiring server-side mod installation, SVC QuickCall connects to an external relay/signaling server: • What is transmitted: Only your Minecraft UUID/username (for player matching), DND status, call signaling events (ring/accept/decline), and routed call audio packets. • Your IP is safe: Your personal IP address is never exposed directly to other players. All traffic is routed through the relay server, and no personal data, chat logs, or voice audio are ever recorded or stored.

📥 Installation (Client-Side)

Install Fabric Loader and Fabric API (0.141.1+1.21.11 or newer) for Minecraft 1.21.11.
Install Simple Voice Chat (API 2.6.x compatible) on your client.
Download svc-quickcall-*.jar and place it into your .minecraft/mods folder.
Launch Minecraft, press V to open the Simple Voice Chat menu, and click the QuickCall buttons!
🛠️ Building from Source

Ensure Java 21 JDK is installed.
Clone the repository and run:bash ./gradlew build Kodu dikkatli kullanın.
Grab the compiled .jar from build/libs/. (Automated builds are also available via the GitHub Actions tab.)
📝 Roadmap & Notes

• Current Controls: Incoming calls use Y / N hotkeys for instant response during gameplay. • Planned Features: Player skin-head avatars in the caller list, recent call history, and favorite contacts.
