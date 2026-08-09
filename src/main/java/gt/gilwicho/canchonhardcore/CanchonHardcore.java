package gt.gilwicho.canchonhardcore;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CanchonHardcore implements ModInitializer {
    public static final String MOD_ID = "canchonhardcore";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(HardcoreManager::start);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (HardcoreManager.isReady()) {
                HardcoreManager.get().stop();
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (HardcoreManager.isReady()) {
                HardcoreManager.get().tick();
            }
        });

        ServerPlayerEvents.JOIN.register(player -> {
            if (HardcoreManager.isReady()) {
                HardcoreManager.get().onJoin(player);
            }
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (HardcoreManager.isReady()) {
                HardcoreManager.get().onRespawn(newPlayer);
            }
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (HardcoreManager.isReady() && entity instanceof ServerPlayer player) {
                HardcoreManager.get().onDeath(player);
            }
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (HardcoreManager.isReady() && damageTaken > 0.0F) {
                HardcoreManager.get().onPassiveDamaged(entity, source);
            }
        });

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (HardcoreManager.isReady()) {
                HardcoreManager.get().configureHostile(entity, level);
            }
        });

        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!HardcoreManager.isReady() || level.isClientSide()) {
                return net.minecraft.world.InteractionResult.PASS;
            }
            return HardcoreManager.get().onUseItem(player, player.getItemInHand(hand));
        });

        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!level.isClientSide() && HardcoreManager.isReady()) {
                return HardcoreManager.get().onTombUse(level, player, hit.getBlockPos());
            }
            return net.minecraft.world.InteractionResult.PASS;
        });

        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) ->
                !HardcoreManager.isReady() || HardcoreManager.get().canBreakTomb(level, player, pos));

        registerCommands();
        LOGGER.info("Canchon Hardcore registrado");
    }

    private static void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                Commands.literal("canchon")
                        .then(Commands.literal("estado")
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    player.sendSystemMessage(Component.literal(HardcoreManager.get().status(player))
                                            .withStyle(ChatFormatting.GOLD));
                                    return 1;
                                }))
                        .then(Commands.literal("pvp")
                                .executes(context -> {
                                    boolean active = HardcoreManager.get().isPvpEnabled();
                                    context.getSource().sendSuccess(() -> Component.literal(
                                            "PVP " + (active ? "ACTIVADO" : "desactivado"))
                                            .withStyle(active ? ChatFormatting.RED : ChatFormatting.GREEN), false);
                                    return 1;
                                }))
                        .then(Commands.literal("pocion")
                                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                                .then(Commands.argument("jugador", EntityArgument.player())
                                        .executes(context -> {
                                            ServerPlayer target = EntityArgument.getPlayer(context, "jugador");
                                            ItemStack potion = HardcoreManager.get().createLifePotion(3);
                                            target.getInventory().placeItemBackInInventory(potion);
                                            context.getSource().sendSuccess(() -> Component.literal(
                                                    "Se entregaron 3 Pociones de Vida a " + target.getScoreboardName()), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("nuclear")
                                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                                .then(Commands.argument("jugador", EntityArgument.player())
                                        .executes(context -> HardcoreManager.get().spawnNuclearCreeper(
                                                EntityArgument.getPlayer(context, "jugador")) == null ? 0 : 1)))
                        .then(Commands.literal("setvidas")
                                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                                .then(Commands.argument("jugador", EntityArgument.player())
                                        .then(Commands.argument("cantidad", IntegerArgumentType.integer(0, 3))
                                                .executes(context -> {
                                                    ServerPlayer target = EntityArgument.getPlayer(context, "jugador");
                                                    int lives = IntegerArgumentType.getInteger(context, "cantidad");
                                                    HardcoreManager.get().setLives(target, lives);
                                                    context.getSource().sendSuccess(() -> Component.literal(
                                                            "Vidas de " + target.getScoreboardName() + ": " + lives), true);
                                                    return 1;
                                                }))))
                        .then(Commands.literal("recargar")
                                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                                .executes(context -> {
                                    HardcoreManager.get().reloadConfig();
                                    context.getSource().sendSuccess(() -> Component.literal(
                                            "Configuracion de Canchon Hardcore recargada."), true);
                                    return 1;
                                }))
        ));
    }
}
