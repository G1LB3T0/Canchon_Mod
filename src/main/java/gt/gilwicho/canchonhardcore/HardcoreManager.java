package gt.gilwicho.canchonhardcore;

import gt.gilwicho.canchonhardcore.mixin.CreeperAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.minecraft.network.chat.numbers.BlankFormat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

public final class HardcoreManager {
    private static final ZoneId GUATEMALA = ZoneId.of("America/Guatemala");
    private static HardcoreManager instance;

    private final MinecraftServer server;
    private HardcoreConfig config;
    private final HardcoreData data;
    private final Map<UUID, AngryAnimal> angryAnimals = new HashMap<>();
    private final Set<UUID> sidebarInitialized = new HashSet<>();
    private final List<Tomb> tombs = new ArrayList<>();
    private final Objective sidebarObjective;
    private long serverTicks;

    private static final String SIDEBAR_OBJECTIVE = "canchon_sidebar";

    private HardcoreManager(MinecraftServer server) {
        this.server = server;
        this.config = HardcoreConfig.load();
        this.data = HardcoreData.load(server);
        this.sidebarObjective = new Objective(
                new Scoreboard(),
                SIDEBAR_OBJECTIVE,
                ObjectiveCriteria.DUMMY,
                Component.literal("Canchon Hardcore").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                ObjectiveCriteria.RenderType.INTEGER,
                false,
                BlankFormat.INSTANCE);
        restoreTombs();
        long cycle = pvpCycleTicks();
        if (cycle > 0) {
            data.pvpElapsedTicks %= cycle;
        }
    }

    public static void start(MinecraftServer server) {
        instance = new HardcoreManager(server);
        instance.configureExistingCreepers();
        instance.setupSidebar();
        instance.refreshSidebar();
        CanchonHardcore.LOGGER.info("Canchon Hardcore listo");
    }

    public static boolean isReady() {
        return instance != null;
    }

    public static HardcoreManager get() {
        return instance;
    }

    public HardcoreConfig config() {
        return config;
    }

    public void reloadConfig() {
        config = HardcoreConfig.load();
        data.pvpElapsedTicks %= pvpCycleTicks();
    }

    public void stop() {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (sidebarInitialized.contains(player.getUUID())) {
                player.connection.send(new ClientboundSetObjectivePacket(
                        sidebarObjective, ClientboundSetObjectivePacket.METHOD_REMOVE));
            }
        }
        saveTombs();
        data.save();
        instance = null;
    }

    public PlayerData getData(ServerPlayer player) {
        return getData(player.getUUID());
    }

    public PlayerData getData(UUID playerId) {
        return data.players.computeIfAbsent(playerId.toString(), ignored -> {
            PlayerData created = new PlayerData();
            created.day = today();
            created.lives = config.dailyLives;
            created.maxHealth = config.startingMaxHealth;
            return created;
        });
    }

    public void onJoin(ServerPlayer player) {
        sidebarInitialized.remove(player.getUUID());
        PlayerData playerData = getData(player);
        boolean wasLocked = playerData.locked;
        resetDayIfNeeded(playerData);

        if (wasLocked && !playerData.locked && player.gameMode() == GameType.SPECTATOR) {
            player.setGameMode(GameType.SURVIVAL);
        }

        applyMaxHealth(player, playerData);
        refreshTabList();
        refreshSidebar();

        if (playerData.locked || playerData.lives <= 0) {
            playerData.locked = true;
            player.setGameMode(GameType.SPECTATOR);
            player.sendSystemMessage(Component.literal(
                    "Perdiste tus 3 vidas de hoy. Estas en modo espectador hasta manana.")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        if (playerData.onlineSeconds >= config.dailyPlayMinutes * 60) {
            server.execute(() -> player.connection.disconnect(Component.literal(
                    "Ya completaste tus 3 horas de juego de hoy.").withStyle(ChatFormatting.RED)));
            return;
        }

        int remaining = Math.max(0, config.dailyPlayMinutes * 60 - playerData.onlineSeconds);
        player.sendSystemMessage(Component.literal("Vidas: " + playerData.lives + "/" + config.dailyLives
                + " | Corazones maximos: " + formatHearts(playerData.maxHealth)
                + " | Tiempo restante: " + formatTime(remaining)).withStyle(ChatFormatting.GOLD));
    }

    public void onRespawn(ServerPlayer player) {
        sidebarInitialized.remove(player.getUUID());
        PlayerData playerData = getData(player);
        boolean wasLocked = playerData.locked;
        resetDayIfNeeded(playerData);

        if (wasLocked && !playerData.locked && player.gameMode() == GameType.SPECTATOR) {
            player.setGameMode(GameType.SURVIVAL);
        }

        applyMaxHealth(player, playerData);
        if (playerData.locked || playerData.lives <= 0) {
            playerData.locked = true;
            player.setGameMode(GameType.SPECTATOR);
        }
        refreshTabList();
        refreshSidebar();
    }

    public void onDeath(ServerPlayer player) {
        PlayerData playerData = getData(player);
        resetDayIfNeeded(playerData);
        playerData.lives = Math.max(0, playerData.lives - 1);
        playerData.maxHealth = Math.max(config.minimumMaxHealth,
                playerData.maxHealth - config.healthLostPerDeath);
        applyMaxHealth(player, playerData);

        server.getPlayerList().broadcastSystemMessage(Component.literal(player.getScoreboardName()
                + " murio. Le quedan " + playerData.lives + " vidas y "
                + formatHearts(playerData.maxHealth) + " corazones maximos.").withStyle(ChatFormatting.RED), false);

        if (playerData.lives <= 0) {
            playerData.locked = true;
            player.setGameMode(GameType.SPECTATOR);
            player.sendSystemMessage(Component.literal(
                    "Perdiste tus 3 vidas de hoy. Estas en modo espectador hasta manana.")
                    .withStyle(ChatFormatting.DARK_RED));
        }

        data.save();
        refreshTabList();
        refreshSidebar();
    }

    /**
     * Captures the inventory before vanilla turns it into loose item entities.
     * Returning false lets vanilla handle the death normally if there is no safe
     * chest location or if the keepInventory gamerule is enabled.
     */
    public boolean captureDeathInventory(ServerPlayer player, ServerLevel level) {
        if (level.getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return false;
        }

        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty()) {
                items.add(stack.copy());
            }
        }
        if (items.isEmpty()) {
            return false;
        }

        TombLocation location = findTombLocation(level, player.blockPosition(), items.size());
        if (location == null) {
            CanchonHardcore.LOGGER.warn("No se encontro espacio para la tumba de {}", player.getScoreboardName());
            return false;
        }

        List<ChestBlockEntity> chests = new ArrayList<>();
        for (BlockPos pos : location.positions) {
            if (!level.setBlock(pos, Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.NORTH)
                    .setValue(ChestBlock.TYPE, ChestType.SINGLE), 3)) {
                for (BlockPos placed : location.positions) {
                    if (level.getBlockState(placed).is(Blocks.CHEST)) {
                        level.removeBlock(placed, false);
                    }
                }
                return false;
            }
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (!(blockEntity instanceof ChestBlockEntity chest)) {
                for (BlockPos placed : location.positions) {
                    if (level.getBlockState(placed).is(Blocks.CHEST)) {
                        level.removeBlock(placed, false);
                    }
                }
                return false;
            }
            chests.add(chest);
        }

        int itemIndex = 0;
        for (ChestBlockEntity chest : chests) {
            for (int slot = 0; slot < chest.getContainerSize() && itemIndex < items.size(); slot++) {
                chest.setItem(slot, items.get(itemIndex++));
            }
            chest.setChanged();
        }

        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            player.getInventory().setItem(slot, ItemStack.EMPTY);
        }

        tombs.add(new Tomb(player.getUUID(), level.dimension(), location.positions,
                level.getGameTime() + config.tombProtectionMinutes * 60L * 20L));
        saveTombs();
        player.sendSystemMessage(Component.literal("Tus objetos quedaron guardados en una tumba protegida durante "
                + config.tombProtectionMinutes + " minutos.").withStyle(ChatFormatting.GOLD));
        return true;
    }

    public InteractionResult onTombUse(Level level, Player player, BlockPos pos) {
        Tomb tomb = findTomb(level, pos);
        if (tomb == null) {
            return InteractionResult.PASS;
        }
        if (isExpired(tomb, level)) {
            tombs.remove(tomb);
            return InteractionResult.PASS;
        }
        if (!player.getUUID().equals(tomb.owner)) {
            player.sendSystemMessage(Component.literal("Esta tumba esta protegida y pertenece a otro jugador.")
                    .withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    public boolean canBreakTomb(Level level, Player player, BlockPos pos) {
        Tomb tomb = findTomb(level, pos);
        if (tomb == null) {
            return true;
        }
        if (isExpired(tomb, level)) {
            tombs.remove(tomb);
            return true;
        }
        player.sendSystemMessage(Component.literal("No podes romper una tumba protegida.")
                .withStyle(ChatFormatting.RED));
        return false;
    }

    private Tomb findTomb(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        for (Tomb tomb : tombs) {
            if (tomb.dimension.equals(serverLevel.dimension()) && tomb.positions.contains(pos)) {
                return tomb;
            }
        }
        return null;
    }

    private boolean isExpired(Tomb tomb, Level level) {
        return level instanceof ServerLevel serverLevel && serverLevel.getGameTime() >= tomb.expiresAt;
    }

    private void tickTombs() {
        Iterator<Tomb> iterator = tombs.iterator();
        boolean changed = false;
        while (iterator.hasNext()) {
            Tomb tomb = iterator.next();
            ServerLevel level = server.getLevel(tomb.dimension);
            if (level == null || level.getGameTime() >= tomb.expiresAt) {
                iterator.remove();
                changed = true;
            }
        }
        if (changed) {
            saveTombs();
            data.save();
        }
    }

    private void restoreTombs() {
        for (HardcoreData.TombData saved : data.tombs) {
            try {
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION,
                        Identifier.parse(saved.dimension));
                ServerLevel level = server.getLevel(dimension);
                BlockPos pos = new BlockPos(saved.x, saved.y, saved.z);
                if (level == null || level.getGameTime() >= saved.expiresAt
                        || !level.getBlockState(pos).is(Blocks.CHEST)) {
                    continue;
                }
                tombs.add(new Tomb(UUID.fromString(saved.owner), dimension, List.of(pos.immutable()), saved.expiresAt));
            } catch (Exception error) {
                CanchonHardcore.LOGGER.warn("Se ignoro una tumba guardada invalida", error);
            }
        }
        saveTombs();
    }

    private void saveTombs() {
        data.tombs.clear();
        for (Tomb tomb : tombs) {
            for (BlockPos pos : tomb.positions) {
                HardcoreData.TombData saved = new HardcoreData.TombData();
                saved.owner = tomb.owner.toString();
                saved.dimension = tomb.dimension.identifier().toString();
                saved.x = pos.getX();
                saved.y = pos.getY();
                saved.z = pos.getZ();
                saved.expiresAt = tomb.expiresAt;
                data.tombs.add(saved);
            }
        }
    }

    private TombLocation findTombLocation(ServerLevel level, BlockPos origin, int itemCount) {
        int chestCount = Math.max(1, (itemCount + 26) / 27);
        if (chestCount > 2) {
            return null;
        }

        for (int radius = 0; radius <= 6; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    BlockPos candidate = new BlockPos(origin.getX() + dx, origin.getY(), origin.getZ() + dz);
                    TombLocation location = findTombLocationAt(level, candidate, chestCount);
                    if (location != null) {
                        return location;
                    }
                }
            }
        }

        int surfaceRadius = 8;
        for (int dx = -surfaceRadius; dx <= surfaceRadius; dx++) {
            for (int dz = -surfaceRadius; dz <= surfaceRadius; dz++) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                TombLocation location = findTombLocationAt(level, new BlockPos(x, y, z), chestCount);
                if (location != null) {
                    return location;
                }
            }
        }
        return null;
    }

    private TombLocation findTombLocationAt(ServerLevel level, BlockPos candidate, int chestCount) {
        if (!canPlaceTombChest(level, candidate)) {
            return null;
        }
        if (chestCount == 1) {
            return new TombLocation(List.of(candidate.immutable()));
        }

        for (Direction direction : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockPos second = candidate.relative(direction);
            if (canPlaceTombChest(level, second)) {
                return new TombLocation(List.of(candidate.immutable(), second.immutable()));
            }
        }
        return null;
    }

    private boolean canPlaceTombChest(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).isAir() || !level.getFluidState(pos).isEmpty()) {
            return false;
        }
        BlockPos below = pos.below();
        return !level.getBlockState(below).isAir() && level.getFluidState(below).isEmpty();
    }

    public void scaleVillagerPrices(AbstractVillager villager, MerchantOffers offers) {
        if (offers == null || villager.entityTags().contains("canchon_prices_scaled")) {
            return;
        }

        for (int index = 0; index < offers.size(); index++) {
            MerchantOffer offer = offers.get(index);
            ItemCost costA = multiplyCost(offer.getItemCostA());
            Optional<ItemCost> costB = offer.getItemCostB().map(this::multiplyCost);
            MerchantOffer scaled = new MerchantOffer(costA, costB, offer.getResult().copy(),
                    offer.getMaxUses(), offer.getXp(), offer.getPriceMultiplier());
            scaled.setSpecialPriceDiff(offer.getSpecialPriceDiff());
            for (int use = 0; use < offer.getUses(); use++) {
                scaled.increaseUses();
            }
            offers.set(index, scaled);
        }
        villager.addTag("canchon_prices_scaled");
    }

    private ItemCost multiplyCost(ItemCost cost) {
        int multipliedCount = (int) Math.ceil(cost.count() * config.villagerPriceMultiplier);
        return new ItemCost(cost.item(), Math.max(1, multipliedCount), cost.components());
    }

    public void tick() {
        serverTicks++;
        tickPvp();
        tickAngryAnimals();
        tickTombs();

        if (!server.getPlayerList().getPlayers().isEmpty()) {
            data.nuclearElapsedTicks++;
            if (data.nuclearElapsedTicks >= config.nuclearCheckMinutes * 60L * 20L) {
                data.nuclearElapsedTicks = 0;
                RandomSource random = server.overworld().getRandom();
                for (ServerPlayer player : new ArrayList<>(server.getPlayerList().getPlayers())) {
                    if (player.isAlive() && random.nextDouble() < config.nuclearSpawnChance) {
                        spawnNuclearCreeper(player);
                    }
                }
            }
        }

        if (!server.getPlayerList().getPlayers().isEmpty()) {
            data.chickenJockeyElapsedTicks++;
            if (data.chickenJockeyElapsedTicks >= config.chickenJockeyCheckMinutes * 60L * 20L) {
                data.chickenJockeyElapsedTicks = 0;
                for (ServerPlayer player : new ArrayList<>(server.getPlayerList().getPlayers())) {
                    if (player.isAlive() && player.getRandom().nextDouble() < config.chickenJockeySpawnChance) {
                        spawnChickenJockey(player);
                    }
                }
            }
        }

        if (serverTicks % 20L == 0L) {
            tickPlayersOneSecond();
        }

        if (serverTicks % 100L == 0L) {
            refreshTabList();
        }

        if (serverTicks % 1200L == 0L) {
            data.save();
        }
    }

    private void tickPlayersOneSecond() {
        for (ServerPlayer player : new ArrayList<>(server.getPlayerList().getPlayers())) {
            PlayerData playerData = getData(player);
            boolean wasLocked = playerData.locked;
            resetDayIfNeeded(playerData);

            if (wasLocked && !playerData.locked && player.gameMode() == GameType.SPECTATOR) {
                player.setGameMode(GameType.SURVIVAL);
                player.sendSystemMessage(Component.literal(
                        "Tus vidas se reiniciaron. Volviste al modo supervivencia.")
                        .withStyle(ChatFormatting.GREEN));
            }

            applyMaxHealth(player, playerData);

            if (playerData.locked || playerData.lives <= 0) {
                player.setGameMode(GameType.SPECTATOR);
                continue;
            }

            playerData.onlineSeconds++;
            int remaining = config.dailyPlayMinutes * 60 - playerData.onlineSeconds;
            if (remaining == 1800 || remaining == 600 || remaining == 300 || remaining == 60) {
                player.sendSystemMessage(Component.literal("Te quedan " + formatTime(remaining)
                        + " de juego hoy.").withStyle(ChatFormatting.YELLOW), true);
            }
            if (remaining <= 0) {
                player.connection.disconnect(Component.literal("Completaste tus 3 horas de juego de hoy.")
                        .withStyle(ChatFormatting.RED));
            }
        }
        refreshSidebar();
    }

    private void tickPvp() {
        if (server.getPlayerList().getPlayers().isEmpty()) {
            return;
        }

        long safeTicks = config.safePvpMinutes * 60L * 20L;
        long cycleTicks = pvpCycleTicks();
        data.pvpElapsedTicks++;

        if (data.pvpElapsedTicks == safeTicks) {
            server.getPlayerList().broadcastSystemMessage(Component.literal(
                    "PVP ACTIVADO durante " + config.activePvpMinutes + " minutos").withStyle(ChatFormatting.DARK_RED), false);
        }

        if (data.pvpElapsedTicks >= cycleTicks) {
            data.pvpElapsedTicks = 0;
            server.getPlayerList().broadcastSystemMessage(Component.literal(
                    "PVP DESACTIVADO. Inicia otra hora segura.").withStyle(ChatFormatting.GREEN), false);
        }
    }

    public boolean isPvpEnabled() {
        return data.pvpElapsedTicks >= config.safePvpMinutes * 60L * 20L;
    }

    public boolean shouldBlockPvpDamage(ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source) {
        Entity attacker = source.getEntity();
        return !isPvpEnabled() && attacker instanceof Player && attacker != victim;
    }

    public Component tabName(ServerPlayer player) {
        PlayerData playerData = getData(player);
        resetDayIfNeeded(playerData);
        return Component.literal("[" + playerData.lives + " vidas | " + formatHearts(playerData.maxHealth)
                + " corazones] ").withStyle(playerData.lives <= 1 ? ChatFormatting.RED : ChatFormatting.GREEN)
                .append(Component.literal(player.getScoreboardName()).withStyle(ChatFormatting.WHITE));
    }

    public InteractionResult onUseItem(Player player, ItemStack stack) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        if (isLifePotion(stack)) {
            PlayerData playerData = getData(serverPlayer);
            if (playerData.maxHealth >= config.startingMaxHealth) {
                serverPlayer.sendSystemMessage(Component.literal("Ya tenes todos tus corazones.")
                        .withStyle(ChatFormatting.YELLOW), true);
                return InteractionResult.FAIL;
            }
        }

        if (stack.getItem() == Items.GOLDEN_APPLE || stack.getItem() == Items.ENCHANTED_GOLDEN_APPLE) {
            if (serverPlayer.getCooldowns().isOnCooldown(stack)) {
                serverPlayer.sendSystemMessage(Component.literal("Todavia no podes comer otra manzana dorada.")
                        .withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
        }

        return InteractionResult.PASS;
    }

    public void onItemFinished(ItemStack originalStack, LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player)) {
            return;
        }

        if (isLifePotion(originalStack)) {
            useLifePotion(player);
            return;
        }

        if (originalStack.getItem() == Items.GOLDEN_APPLE) {
            player.getCooldowns().addCooldown(originalStack, config.goldenAppleCooldownSeconds * 20);
            replaceGoldenAppleEffects(player, false);
        } else if (originalStack.getItem() == Items.ENCHANTED_GOLDEN_APPLE) {
            player.getCooldowns().addCooldown(originalStack, config.enchantedGoldenAppleCooldownSeconds * 20);
            replaceGoldenAppleEffects(player, true);
        }
    }

    public void onLifePotionSplash(ServerLevel level, ItemStack stack, HitResult hitResult) {
        if (!isLifePotion(stack)) {
            return;
        }

        Vec3 impact = hitResult.getLocation();
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && player.position().distanceToSqr(impact) <= 16.0) {
                useLifePotion(player);
            }
        }
    }

    private void useLifePotion(ServerPlayer player) {
        PlayerData playerData = getData(player);
        if (playerData.maxHealth >= config.startingMaxHealth) {
            player.sendSystemMessage(Component.literal("Ya tenes todos tus corazones.")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        double totalChance = config.lifePotionPoisonChance + config.lifePotionFailureChance
                + config.lifePotionSuccessChance;
        double roll = player.getRandom().nextDouble() * Math.max(totalChance, 1.0E-6);
        if (roll < config.lifePotionPoisonChance) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON,
                    config.lifePotionPoisonSeconds * 20, 1));
            player.sendSystemMessage(Component.literal("La pocion estaba infectada.")
                    .withStyle(ChatFormatting.DARK_GREEN));
            return;
        }

        if (roll < config.lifePotionPoisonChance + config.lifePotionFailureChance) {
            player.sendSystemMessage(Component.literal("La pocion fallo y no recuperaste ningun corazon.")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }

        playerData.maxHealth = Math.min(config.startingMaxHealth, playerData.maxHealth + 2.0);
        applyMaxHealth(player, playerData);
        player.sendSystemMessage(Component.literal("Recuperaste un corazon permanente.")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        data.save();
        refreshTabList();
        refreshSidebar();
    }

    private void replaceGoldenAppleEffects(ServerPlayer player, boolean enchanted) {
        player.removeEffect(MobEffects.REGENERATION);
        player.removeEffect(MobEffects.ABSORPTION);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, enchanted ? 200 : 100, enchanted ? 1 : 0));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, enchanted ? 1200 : 600, enchanted ? 1 : 0));
        if (enchanted) {
            player.removeEffect(MobEffects.RESISTANCE);
            player.removeEffect(MobEffects.FIRE_RESISTANCE);
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1200, 0));
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200, 0));
        }
    }

    public ItemStack createLifePotion(int count) {
        ItemStack stack = new ItemStack(Items.POTION, count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Pocion de Vida")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("canchon_life_potion", true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public boolean isLifePotion(ItemStack stack) {
        if (stack.getItem() != Items.POTION
                && stack.getItem() != Items.SPLASH_POTION) {
            return false;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null && customData.copyTag().getBooleanOr("canchon_life_potion", false)) {
            return true;
        }

        Component customName = stack.get(DataComponents.CUSTOM_NAME);
        return customName != null && customName.getString().equals("Pocion de Vida");
    }

    public void configureHostile(Entity entity, ServerLevel level) {
        if (entity instanceof Creeper creeper) {
            creeper.getEntityData().set(CreeperAccessor.canchon$getPoweredData(), true);
            return;
        }

        if (!(entity instanceof Mob mob) || (!(mob instanceof Zombie) && !(mob instanceof AbstractSkeleton))) {
            return;
        }
        // Los mobs normales y los especiales se marcan para no volver a sortear
        // la probabilidad cada vez que el chunk o la entidad se carga.
        if (mob.entityTags().contains("canchon_mob_checked")
                || mob.entityTags().contains("canchon_tiered")) {
            return;
        }

        mob.addTag("canchon_mob_checked");

        // Solo una parte pequeña de los zombies y esqueletos se vuelve especial.
        if (level.getRandom().nextDouble() >= config.specialMobChance) {
            return;
        }

        double mobChanceTotal = config.superMobChance + config.mediumMobChance + config.difficultMobChance;
        double roll = level.getRandom().nextDouble() * Math.max(mobChanceTotal, 1.0E-6);
        MobTier tier;
        if (roll < config.superMobChance) {
            tier = new MobTier("SUPER DIFICIL", ChatFormatting.RED, config.superEnchantLevel, config.superMobHealth, 1.35);
        } else if (roll < config.superMobChance + config.mediumMobChance) {
            tier = new MobTier("MEDIO DIFICIL", ChatFormatting.YELLOW, config.mediumEnchantLevel, config.mediumMobHealth, 1.20);
        } else {
            tier = new MobTier("DIFICIL", ChatFormatting.GREEN, config.difficultEnchantLevel, config.difficultMobHealth, 1.08);
        }

        mob.addTag("canchon_tiered");

        mob.setCustomName(Component.literal(tier.name).withStyle(tier.color));
        mob.setCustomNameVisible(true);
        setAttribute(mob, Attributes.MAX_HEALTH, tier.health);
        setAttribute(mob, Attributes.MOVEMENT_SPEED,
                mob.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() * tier.speedMultiplier);
        mob.setHealth((float) tier.health);

        Registry<Enchantment> enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack weapon;
        if (mob instanceof AbstractSkeleton) {
            weapon = new ItemStack(Items.BOW);
            weapon.enchant(enchantments.getOrThrow(Enchantments.POWER), tier.enchantLevel);
            weapon.enchant(enchantments.getOrThrow(Enchantments.PUNCH), Math.max(2, tier.enchantLevel / 5));
        } else {
            weapon = new ItemStack(tier.enchantLevel >= 255 ? Items.NETHERITE_SWORD
                    : tier.enchantLevel >= 15 ? Items.DIAMOND_SWORD : Items.IRON_SWORD);
            weapon.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), tier.enchantLevel);
            weapon.enchant(enchantments.getOrThrow(Enchantments.KNOCKBACK), Math.max(2, tier.enchantLevel / 5));
        }

        mob.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        mob.setDropChance(EquipmentSlot.MAINHAND, config.hostileItemDropChance);
        mob.setPersistenceRequired();
    }

    private void configureExistingCreepers() {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Creeper creeper) {
                    creeper.getEntityData().set(CreeperAccessor.canchon$getPoweredData(), true);
                }
            }
        }
    }

    public void onPassiveDamaged(LivingEntity entity, net.minecraft.world.damagesource.DamageSource source) {
        if (!(entity instanceof Animal animal) || !(source.getEntity() instanceof ServerPlayer attacker)) {
            return;
        }
        angryAnimals.put(animal.getUUID(), new AngryAnimal(animal, attacker.getUUID(),
                serverTicks + config.passiveAngerSeconds * 20L, serverTicks));
        animal.setTarget(attacker);
    }

    private void tickAngryAnimals() {
        var iterator = angryAnimals.entrySet().iterator();
        while (iterator.hasNext()) {
            AngryAnimal anger = iterator.next().getValue();
            Animal animal = anger.animal;
            ServerPlayer target = server.getPlayerList().getPlayer(anger.targetId);
            if (animal.isRemoved() || !animal.isAlive() || target == null || !target.isAlive()
                    || serverTicks >= anger.expiresAt || animal.level() != target.level()) {
                if (!animal.isRemoved()) {
                    animal.setTarget(null);
                    animal.getNavigation().stop();
                }
                iterator.remove();
                continue;
            }

            animal.setTarget(target);
            animal.getNavigation().moveTo(target, 1.35);
            if (animal.distanceToSqr(target) <= 4.0 && serverTicks >= anger.nextHitAt) {
                target.hurtServer((ServerLevel) target.level(), target.damageSources().mobAttack(animal),
                        config.passiveAttackDamage);
                anger.nextHitAt = serverTicks + 20L;
            }
        }
    }

    public Creeper spawnNuclearCreeper(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        RandomSource random = level.getRandom();
        double angle = random.nextDouble() * Math.PI * 2.0;
        int x = player.blockPosition().getX() + (int) Math.round(Math.cos(angle) * config.nuclearSpawnDistance);
        int z = player.blockPosition().getZ() + (int) Math.round(Math.sin(angle) * config.nuclearSpawnDistance);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);

        Creeper creeper = EntityTypes.CREEPER.create(level, EntitySpawnReason.EVENT);
        if (creeper == null) {
            return null;
        }
        creeper.setPos(x + 0.5, y, z + 0.5);
        setAttribute(creeper, Attributes.MAX_HEALTH, config.nuclearHealth);
        creeper.setHealth((float) config.nuclearHealth);
        creeper.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, MobEffectInstance.INFINITE_DURATION,
                0, false, false));
        creeper.setTarget(player);
        creeper.setPersistenceRequired();
        creeper.setInvulnerable(true);
        creeper.setSwellDir(1);
        creeper.addTag("canchon_nuclear");
        creeper.getEntityData().set(CreeperAccessor.canchon$getPoweredData(), true);
        ((CreeperAccessor) creeper).canchon$setExplosionRadius(config.nuclearExplosionRadius);
        ((CreeperAccessor) creeper).canchon$setMaxSwell(config.nuclearFuseTicks);
        level.addFreshEntity(creeper);

        server.getPlayerList().broadcastSystemMessage(Component.literal(
                "ALERTA: Un creeper nuclear aparecio cerca de " + player.getScoreboardName() + ". CORRAN.")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
        return creeper;
    }

    private void spawnChickenJockey(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        RandomSource random = level.getRandom();
        double angle = random.nextDouble() * Math.PI * 2.0;
        int x = player.blockPosition().getX() + (int) Math.round(Math.cos(angle) * config.chickenJockeySpawnDistance);
        int z = player.blockPosition().getZ() + (int) Math.round(Math.sin(angle) * config.chickenJockeySpawnDistance);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);

        Chicken chicken = EntityTypes.CHICKEN.create(level, EntitySpawnReason.EVENT);
        Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.EVENT);
        if (chicken == null || zombie == null) {
            return;
        }

        chicken.setPos(x + 0.5, y, z + 0.5);
        zombie.setPos(x + 0.5, y + 0.1, z + 0.5);
        zombie.setBaby(true);
        zombie.setTarget(player);
        chicken.setPersistenceRequired();
        zombie.setPersistenceRequired();
        chicken.addTag("canchon_chicken_jockey");
        zombie.addTag("canchon_chicken_jockey");
        level.addFreshEntity(chicken);
        level.addFreshEntity(zombie);
        zombie.startRiding(chicken);

        server.getPlayerList().broadcastSystemMessage(Component.literal(
                "ALERTA: Un Chicken Jockey aparecio cerca de " + player.getScoreboardName() + ".")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
    }

    public void setLives(ServerPlayer player, int lives) {
        PlayerData playerData = getData(player);
        playerData.lives = Math.max(0, Math.min(config.dailyLives, lives));
        playerData.locked = playerData.lives <= 0;
        data.save();
        refreshTabList();
        refreshSidebar();
    }

    public String status(ServerPlayer player) {
        PlayerData playerData = getData(player);
        int remaining = Math.max(0, config.dailyPlayMinutes * 60 - playerData.onlineSeconds);
        return "Vidas " + playerData.lives + "/" + config.dailyLives
                + " | Corazones " + formatHearts(playerData.maxHealth)
                + " | Tiempo " + formatTime(remaining)
                + " | PVP " + (isPvpEnabled() ? "ACTIVO" : "apagado");
    }

    private void resetDayIfNeeded(PlayerData playerData) {
        String today = today();
        if (!today.equals(playerData.day)) {
            playerData.day = today;
            playerData.lives = config.dailyLives;
            playerData.onlineSeconds = 0;
            playerData.locked = false;
            data.save();
        }
    }

    private void applyMaxHealth(ServerPlayer player, PlayerData playerData) {
        setAttribute(player, Attributes.MAX_HEALTH, playerData.maxHealth);
        if (player.getHealth() > playerData.maxHealth) {
            player.setHealth((float) playerData.maxHealth);
        }
    }

    private static void setAttribute(LivingEntity entity, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
                                     double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    private void refreshTabList() {
        if (server.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME,
                server.getPlayerList().getPlayers().getFirst()));
        for (int index = 1; index < server.getPlayerList().getPlayers().size(); index++) {
            server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                    ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME,
                    server.getPlayerList().getPlayers().get(index)));
        }
    }

    private void setupSidebar() {
        Objective previous = server.getScoreboard().getObjective(SIDEBAR_OBJECTIVE);
        if (previous != null) {
            server.getScoreboard().removeObjective(previous);
        }
        sidebarInitialized.clear();
    }

    private void refreshSidebar() {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendSidebar(player);
        }
    }

    private void sendSidebar(ServerPlayer player) {
        if (sidebarInitialized.add(player.getUUID())) {
            player.connection.send(new ClientboundSetObjectivePacket(
                    sidebarObjective, ClientboundSetObjectivePacket.METHOD_ADD));
            player.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, sidebarObjective));
        }

        boolean pvpEnabled = isPvpEnabled();
        sendSidebarLine(player, "canchon_pvp_state", 3,
                Component.literal(pvpEnabled ? "PVP: ACTIVADO" : "PVP: APAGADO")
                        .withStyle(pvpEnabled ? ChatFormatting.RED : ChatFormatting.GREEN));
        sendSidebarLine(player, "canchon_pvp_timer", 2,
                Component.literal(pvpCountdown()).withStyle(ChatFormatting.YELLOW));

        PlayerData playerData = getData(player);
        sendSidebarLine(player, "canchon_player_data", 1, Component.literal(
                "Vidas " + playerData.lives + "/" + config.dailyLives
                        + " | " + formatHearts(playerData.maxHealth) + " corazones")
                .withStyle(ChatFormatting.WHITE));
    }

    private void sendSidebarLine(ServerPlayer player, String owner, int score, Component display) {
        player.connection.send(new ClientboundSetScorePacket(
                owner,
                SIDEBAR_OBJECTIVE,
                score,
                Optional.of(display),
                Optional.of(BlankFormat.INSTANCE)));
    }

    private String pvpCountdown() {
        long remainingTicks = isPvpEnabled()
                ? pvpCycleTicks() - data.pvpElapsedTicks
                : config.safePvpMinutes * 60L * 20L - data.pvpElapsedTicks;
        int remainingSeconds = (int) Math.max(0L, (remainingTicks + 19L) / 20L);
        return (isPvpEnabled() ? "Termina en: " : "Se activa en: ") + formatTime(remainingSeconds);
    }

    private long pvpCycleTicks() {
        return (config.safePvpMinutes + config.activePvpMinutes) * 60L * 20L;
    }

    private static String today() {
        return LocalDate.now(GUATEMALA).toString();
    }

    private static String formatHearts(double healthPoints) {
        double hearts = healthPoints / 2.0;
        return hearts == Math.floor(hearts) ? Integer.toString((int) hearts) : Double.toString(hearts);
    }

    private static String formatTime(int seconds) {
        int safe = Math.max(0, seconds);
        int hours = safe / 3600;
        int minutes = (safe % 3600) / 60;
        int remainingSeconds = safe % 60;
        return hours > 0 ? String.format("%dh %02dm", hours, minutes)
                : String.format("%dm %02ds", minutes, remainingSeconds);
    }

    private static final class AngryAnimal {
        private final Animal animal;
        private final UUID targetId;
        private final long expiresAt;
        private long nextHitAt;

        private AngryAnimal(Animal animal, UUID targetId, long expiresAt, long nextHitAt) {
            this.animal = animal;
            this.targetId = targetId;
            this.expiresAt = expiresAt;
            this.nextHitAt = nextHitAt;
        }
    }

    private record MobTier(String name, ChatFormatting color, int enchantLevel, double health,
                           double speedMultiplier) {
    }

    private record TombLocation(List<BlockPos> positions) {
    }

    private static final class Tomb {
        private final UUID owner;
        private final net.minecraft.resources.ResourceKey<Level> dimension;
        private final List<BlockPos> positions;
        private final long expiresAt;

        private Tomb(UUID owner, net.minecraft.resources.ResourceKey<Level> dimension,
                     List<BlockPos> positions, long expiresAt) {
            this.owner = owner;
            this.dimension = dimension;
            this.positions = positions;
            this.expiresAt = expiresAt;
        }
    }
}
