package gt.gilwicho.canchonhardcore.mixin;

import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.network.syncher.EntityDataAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Creeper.class)
public interface CreeperAccessor {
    @Accessor("DATA_IS_POWERED")
    static EntityDataAccessor<Boolean> canchon$getPoweredData() {
        throw new AssertionError();
    }

    @Accessor("explosionRadius")
    void canchon$setExplosionRadius(int radius);

    @Accessor("maxSwell")
    void canchon$setMaxSwell(int ticks);
}
