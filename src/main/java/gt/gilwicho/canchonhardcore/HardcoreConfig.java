package gt.gilwicho.canchonhardcore;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class HardcoreConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("canchonhardcore.json");

    public int dailyLives = 3;
    public int dailyPlayMinutes = 180;
    public int safePvpMinutes = 55;
    public int activePvpMinutes = 5;
    public int startingMaxHealth = 20;
    public int minimumMaxHealth = 2;
    public int healthLostPerDeath = 2;

    public double lifePotionSuccessChance = 0.75;
    public double lifePotionFailureChance = 0.20;
    public double lifePotionPoisonChance = 0.05;
    public int lifePotionPoisonSeconds = 30;

    public double totemFailureChance = 0.30;

    // Probabilidad total de que un zombie o esqueleto sea especial.
    // El resto de mobs conserva su comportamiento normal.
    public double specialMobChance = 0.10;
    public double difficultMobChance = 0.60;
    public double mediumMobChance = 0.30;
    public double superMobChance = 0.10;
    public int difficultEnchantLevel = 5;
    public int mediumEnchantLevel = 15;
    public int superEnchantLevel = 255;
    public double difficultMobHealth = 40.0;
    public double mediumMobHealth = 80.0;
    public double superMobHealth = 200.0;
    public float hostileItemDropChance = 0.05F;

    public int passiveAngerSeconds = 30;
    public float passiveAttackDamage = 4.0F;

    public int nuclearCheckMinutes = 10;
    public double nuclearSpawnChance = 0.01;
    public int nuclearSpawnDistance = 15;
    public double nuclearHealth = 400.0;
    public int nuclearExplosionRadius = 18;
    public int nuclearFuseTicks = 60;

    public int chickenJockeyCheckMinutes = 20;
    public double chickenJockeySpawnChance = 0.10;
    public int chickenJockeySpawnDistance = 12;

    public int tombProtectionMinutes = 7;
    public double villagerPriceMultiplier = 2.5;

    public int goldenAppleCooldownSeconds = 120;
    public int enchantedGoldenAppleCooldownSeconds = 300;

    public static HardcoreConfig load() {
        try {
            Files.createDirectories(PATH.getParent());
            if (Files.exists(PATH)) {
                HardcoreConfig loaded = GSON.fromJson(Files.readString(PATH, StandardCharsets.UTF_8), HardcoreConfig.class);
                if (loaded != null) {
                    loaded.normalize();
                    loaded.save();
                    return loaded;
                }
            }
        } catch (Exception error) {
            CanchonHardcore.LOGGER.error("No se pudo leer la configuracion", error);
        }

        HardcoreConfig config = new HardcoreConfig();
        config.normalize();
        config.save();
        return config;
    }

    public void save() {
        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException error) {
            CanchonHardcore.LOGGER.error("No se pudo guardar la configuracion", error);
        }
    }

    private void normalize() {
        dailyLives = Math.max(1, dailyLives);
        dailyPlayMinutes = Math.max(1, dailyPlayMinutes);
        safePvpMinutes = Math.max(1, safePvpMinutes);
        activePvpMinutes = Math.max(1, activePvpMinutes);
        startingMaxHealth = Math.max(2, startingMaxHealth);
        minimumMaxHealth = Math.max(2, Math.min(startingMaxHealth, minimumMaxHealth));
        healthLostPerDeath = Math.max(1, healthLostPerDeath);
        nuclearCheckMinutes = Math.max(1, nuclearCheckMinutes);
        nuclearSpawnDistance = Math.max(6, nuclearSpawnDistance);
        nuclearExplosionRadius = Math.max(3, nuclearExplosionRadius);
        nuclearFuseTicks = 60;
        chickenJockeyCheckMinutes = Math.max(1, chickenJockeyCheckMinutes);
        chickenJockeySpawnDistance = Math.max(6, chickenJockeySpawnDistance);
        tombProtectionMinutes = Math.max(1, tombProtectionMinutes);
        villagerPriceMultiplier = Math.max(1.0, villagerPriceMultiplier);
        lifePotionSuccessChance = clamp(lifePotionSuccessChance);
        lifePotionFailureChance = clamp(lifePotionFailureChance);
        lifePotionPoisonChance = clamp(lifePotionPoisonChance);
        totemFailureChance = clamp(totemFailureChance);
        specialMobChance = clamp(specialMobChance);
        nuclearSpawnChance = clamp(nuclearSpawnChance);
        chickenJockeySpawnChance = clamp(chickenJockeySpawnChance);
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
