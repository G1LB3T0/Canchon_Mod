package gt.gilwicho.canchonhardcore.mixin;

import gt.gilwicho.canchonhardcore.HardcoreManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "dropEquipment", at = @At("HEAD"), cancellable = true)
    private void canchon$storeDeathInventory(ServerLevel level, CallbackInfo callback) {
        Player player = (Player) (Object) this;
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && HardcoreManager.isReady()
                && HardcoreManager.get().captureDeathInventory(serverPlayer, level)) {
            callback.cancel();
        }
    }

    @Inject(method = "canHarmPlayer", at = @At("HEAD"), cancellable = true)
    private void canchon$blockDirectPvp(Player other, CallbackInfoReturnable<Boolean> callback) {
        if (HardcoreManager.isReady() && !HardcoreManager.get().isPvpEnabled()) {
            callback.setReturnValue(false);
        }
    }
}
