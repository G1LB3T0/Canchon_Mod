package gt.gilwicho.canchonhardcore.mixin;

import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Creeper.class)
public interface CreeperAccessor {
    @Accessor("explosionRadius")
    void canchon$setExplosionRadius(int radius);

    @Accessor("maxSwell")
    void canchon$setMaxSwell(int ticks);
}
