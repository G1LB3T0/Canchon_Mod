package gt.gilwicho.canchonhardcore.mixin;

import gt.gilwicho.canchonhardcore.HardcoreManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Creeper.class)
public abstract class NuclearCreeperMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void canchon$forceFuse(CallbackInfo callback) {
        Creeper creeper = (Creeper) (Object) this;
        if (creeper.entityTags().contains("canchon_nuclear") && creeper.isAlive()) {
            creeper.setSwellDir(1);
        }
    }

    @Inject(method = "explodeCreeper", at = @At("HEAD"))
    private void canchon$instantKill(CallbackInfo callback) {
        Creeper creeper = (Creeper) (Object) this;
        if (!creeper.entityTags().contains("canchon_nuclear")
                || !(creeper.level() instanceof ServerLevel level)
                || !HardcoreManager.isReady()) {
            return;
        }

        double radius = HardcoreManager.get().config().nuclearExplosionRadius;
        double radiusSquared = radius * radius;
        LivingEntity target = creeper.getTarget();
        for (ServerPlayer player : level.players()) {
            if (player.isAlive()
                    && player.gameMode() != GameType.SPECTATOR
                    && (player == target || player.distanceToSqr(creeper) <= radiusSquared)) {
                player.kill(level);
            }
        }
    }
}
