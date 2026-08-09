package gt.gilwicho.canchonhardcore.mixin;

import gt.gilwicho.canchonhardcore.HardcoreManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
public abstract class ItemMixin {
    @Inject(method = "finishUsingItem", at = @At("HEAD"))
    private void canchon$afterFinishUsing(ItemStack stack, Level level, LivingEntity entity,
                                          CallbackInfoReturnable<ItemStack> callback) {
        if (!level.isClientSide() && HardcoreManager.isReady()) {
            HardcoreManager.get().onItemFinished(stack, entity);
        }
    }
}
