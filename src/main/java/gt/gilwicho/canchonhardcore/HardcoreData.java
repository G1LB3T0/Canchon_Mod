package gt.gilwicho.canchonhardcore;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class HardcoreData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public Map<String, PlayerData> players = new HashMap<>();
    public long pvpElapsedTicks;
    public long nuclearElapsedTicks;

    private transient Path path;

    public static HardcoreData load(MinecraftServer server) {
        Path path = server.getWorldPath(LevelResource.ROOT).resolve("canchonhardcore-data.json");
        try {
            if (Files.exists(path)) {
                HardcoreData data = GSON.fromJson(Files.readString(path, StandardCharsets.UTF_8), HardcoreData.class);
                if (data != null) {
                    data.path = path;
                    if (data.players == null) {
                        data.players = new HashMap<>();
                    }
                    return data;
                }
            }
        } catch (Exception error) {
            CanchonHardcore.LOGGER.error("No se pudieron leer los datos del mundo", error);
        }

        HardcoreData data = new HardcoreData();
        data.path = path;
        data.save();
        return data;
    }

    public void save() {
        if (path == null) {
            return;
        }
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException error) {
            CanchonHardcore.LOGGER.error("No se pudieron guardar los datos del mundo", error);
        }
    }
}
