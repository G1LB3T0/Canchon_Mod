package gt.gilwicho.canchonhardcore.mixin;

import gt.gilwicho.canchonhardcore.HardcoreManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
    private void canchon$totemFailure(DamageSource source, CallbackInfoReturnable<Boolean> callback) {
        if (!HardcoreManager.isReady() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }

        LivingEntity entity = (LivingEntity) (Object) this;
        if (!(entity instanceof ServerPlayer player)) {
            return;
        }

        ItemStack protection = ItemStack.EMPTY;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack candidate = player.getItemInHand(hand);
            if (candidate.get(DataComponents.DEATH_PROTECTION) != null) {
                protection = candidate;
                break;
            }
        }

        if (protection.isEmpty()) {
            return;
        }

        if (player.getRandom().nextDouble() < HardcoreManager.get().config().totemFailureChance) {
            protection.shrink(1);
            player.sendSystemMessage(Component.literal("El totem fallo.").withStyle(ChatFormatting.DARK_RED));
            callback.setReturnValue(false);
        }
    }
}
