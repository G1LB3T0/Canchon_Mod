package gt.gilwicho.canchonhardcore.mixin;

import gt.gilwicho.canchonhardcore.HardcoreManager;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractVillager.class)
public abstract class AbstractVillagerMixin {
    @Inject(method = "getOffers", at = @At("RETURN"))
    private void canchon$scalePrices(CallbackInfoReturnable<MerchantOffers> callback) {
        if (HardcoreManager.isReady()) {
            HardcoreManager.get().scaleVillagerPrices(
                    (AbstractVillager) (Object) this, callback.getReturnValue());
        }
    }
}
