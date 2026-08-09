package gt.gilwicho.canchonhardcore.mixin;

import gt.gilwicho.canchonhardcore.HardcoreManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "getTabListDisplayName", at = @At("HEAD"), cancellable = true)
    private void canchon$tabDisplayName(CallbackInfoReturnable<Component> callback) {
        if (HardcoreManager.isReady()) {
            callback.setReturnValue(HardcoreManager.get().tabName((ServerPlayer) (Object) this));
        }
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void canchon$blockIndirectPvp(ServerLevel level, DamageSource source, float amount,
                                          CallbackInfoReturnable<Boolean> callback) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (HardcoreManager.isReady() && HardcoreManager.get().shouldBlockPvpDamage(player, source)) {
            callback.setReturnValue(false);
        }
    }
}
