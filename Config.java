package ru.yori.client;

import net.minecraftforge.fml.loading.FMLPaths;
import ru.yori.client.module.Module;
import ru.yori.client.module.ModuleManager;
import ru.yori.client.module.Setting;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class Config {
    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("yoriclient.properties");
    }

    public static void save() {
        Properties p = new Properties();
        for (Module m : ModuleManager.modules) {
            for (Setting s : m.settings) p.setProperty(m.name + "." + s.name, s.save());
            if (m.persist) p.setProperty(m.name + ".enabled", String.valueOf(m.enabled));
        }
        try {
            Files.createDirectories(file().getParent());
        } catch (IOException ignored) { return; }
        try (OutputStream o = Files.newOutputStream(file())) {
            p.store(o, "YoriClient");
        } catch (IOException ignored) { }
    }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (InputStream i = Files.newInputStream(file())) {
            p.load(i);
        } catch (IOException e) { return; }
        for (Module m : ModuleManager.modules) {
            for (Setting s : m.settings) {
                String v = p.getProperty(m.name + "." + s.name);
                if (v == null) continue;
                try { s.load(v); } catch (RuntimeException ignored) { }
            }
            if (m.persist) {
                String en = p.getProperty(m.name + ".enabled");
                if (en != null) m.enabled = Boolean.parseBoolean(en);
            }
        }
    }
}
