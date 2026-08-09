package gt.gilwicho.canchonhardcore.mixin;

import gt.gilwicho.canchonhardcore.HardcoreManager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "canHarmPlayer", at = @At("HEAD"), cancellable = true)
    private void canchon$blockDirectPvp(Player other, CallbackInfoReturnable<Boolean> callback) {
        if (HardcoreManager.isReady() && !HardcoreManager.get().isPvpEnabled()) {
            callback.setReturnValue(false);
        }
    }
}
