🌟 Overview

SVC QuickCall is a lightweight Fabric mod and Paper/Purpur/Spigot plugin that adds instant, private 1-on-1 voice calls using the Simple Voice Chat API. Tired of tabbing out to Discord just to talk privately with a friend on your SMP? Open the QuickCall menu, pick an online player, and start ringing in 2–3 clicks!

✨ Key Features

• ⚡ 2–3 Click Calling: Zero chat commands, zero room passwords. Just pick an online player and call.
• 🔕 Do Not Disturb (DND): Busy building, mining, or recording? Toggle DND with one click (synchronized with the server) to automatically block incoming calls.
• 🎵 Custom Ringtones: Comes with a built-in looping default ringtone, or upload your own custom .mp3 directly in the settings menu (saved to config/svc-quickcall-ringtone.mp3).
• 🔒 Isolated Private Groups: Automatically creates a hidden, private Simple Voice Chat group for your call and seamlessly restores your previous voice group when the call ends.
• ⌨️ Instant HUD Controls: Clean incoming-call HUD notification with quick Y (Accept) and N (Decline) hotkeys.
• 🪶 Feather-Light Performance: Uses Simple Voice Chat's own UDP audio transport with zero extra port requirements and zero FPS impact.

📥 Installation


1. Client (Players)

1. Install Fabric Loader, Fabric API, and Simple Voice Chat (API 2.6.x compatible) for Minecraft 1.21.11.
2. Download svc-quickcall-1.0.0+1.21.11.jar and place it into your .minecraft/mods folder.
3. Launch Minecraft, press V to open the Simple Voice Chat menu, and click the QuickCall buttons!

2. Server (Choose Your Platform)

• For Fabric Servers (1.21.11): Install Fabric API, Simple Voice Chat, and drop svc-quickcall-1.0.0+1.21.11.jar into the server's mods folder.
• For Paper / Purpur / Spigot Servers (1.21 – 1.21.11): Install Simple Voice Chat and drop svc-quickcall-paper-1.0.0.jar into the server's plugins folder.

🛠️ Building from Source

1. Ensure Java 21 JDK is installed.
2. Clone the repository and run:bash
./gradlew build
Kodu dikkatli kullanın.
3. Grab the compiled .jar files from build/libs/ (Fabric) and paper/build/libs/ (Paper). (Automated builds are also available via the GitHub Actions tab.)

📝 Roadmap & Notes

• Current Controls: Incoming calls use Y / N hotkeys for instant response during gameplay.
• Planned Features: Player skin-head avatars in the caller list, recent call history, and favorite contacts.
