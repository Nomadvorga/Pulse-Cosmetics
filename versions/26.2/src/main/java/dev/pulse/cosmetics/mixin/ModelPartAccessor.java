package dev.pulse.cosmetics.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;

@Mixin(ModelPart.class)
public interface ModelPartAccessor {
    @Accessor("cubes")
    List<ModelPart.Cube> pulsecosmetics$getCuboids();

    @Mutable
    @Accessor("cubes")
    void pulsecosmetics$setCuboids(List<ModelPart.Cube> cuboids);

    @Accessor("children")
    Map<String, ModelPart> pulsecosmetics$getChildren();

    @Mutable
    @Accessor("children")
    void pulsecosmetics$setChildren(Map<String, ModelPart> children);
}
