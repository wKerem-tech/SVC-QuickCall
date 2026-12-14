package dev.svcquickcall.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class QuickCallSettings {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("svc-quickcall.properties");

    private static boolean dnd;
    private static boolean notifications = true;
    private static boolean ringtone = true;

    private QuickCallSettings() {}

    public static void load() {
        Properties properties = new Properties();
        try {
            if (Files.exists(FILE)) {
                try (var reader = Files.newBufferedReader(FILE)) {
                    properties.load(reader);
                }
            }
            dnd = Boolean.parseBoolean(properties.getProperty("dnd", "false"));
            notifications = Boolean.parseBoolean(properties.getProperty("notifications", "true"));
            ringtone = Boolean.parseBoolean(properties.getProperty("ringtone", "true"));
        } catch (IOException ignored) {
            dnd = false;
            notifications = true;
            ringtone = true;
        }
    }

    public static void save() {
        Properties properties = new Properties();
        properties.setProperty("dnd", Boolean.toString(dnd));
        properties.setProperty("notifications", Boolean.toString(notifications));
        properties.setProperty("ringtone", Boolean.toString(ringtone));
        try {
            Files.createDirectories(FILE.getParent());
            try (var writer = Files.newBufferedWriter(FILE)) {
                properties.store(writer, "SVC QuickCall client settings");
            }
        } catch (IOException ignored) { }
    }

    public static boolean dnd() { return dnd; }
    public static boolean notifications() { return notifications; }
    public static boolean ringtone() { return ringtone; }

    public static void setDnd(boolean value) {
        dnd = value;
        save();
    }
    public static void setNotifications(boolean value) {
        notifications = value;
        save();
    }
    public static void setRingtone(boolean value) {
        ringtone = value;
        save();
    }
}
