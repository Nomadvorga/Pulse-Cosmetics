package dev.pulse.cosmetics.mixin;

import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;

@Mixin(ModelPart.class)
public interface ModelPartAccessor {
    @Accessor("cuboids")
    List<ModelPart.Cuboid> pulsecosmetics$getCuboids();

    @Mutable
    @Accessor("cuboids")
    void pulsecosmetics$setCuboids(List<ModelPart.Cuboid> cuboids);

    @Accessor("children")
    Map<String, ModelPart> pulsecosmetics$getChildren();

    @Mutable
    @Accessor("children")
    void pulsecosmetics$setChildren(Map<String, ModelPart> children);
}
