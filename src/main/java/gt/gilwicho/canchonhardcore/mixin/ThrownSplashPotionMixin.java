package gt.gilwicho.canchonhardcore.mixin;

import gt.gilwicho.canchonhardcore.HardcoreManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownSplashPotion.class)
public abstract class ThrownSplashPotionMixin {
    @Inject(method = "onHitAsPotion", at = @At("HEAD"))
    private void canchon$lifePotionSplash(ServerLevel level, ItemStack stack, HitResult hitResult,
                                           CallbackInfo callback) {
        if (HardcoreManager.isReady()) {
            HardcoreManager.get().onLifePotionSplash(level, stack, hitResult);
        }
    }
}
