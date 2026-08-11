package dev.pulse.cosmetics.pulserender;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.pulse.cosmetics.CosmeticEntry;
import dev.pulse.cosmetics.VersionCompat;
import dev.pulse.cosmetics.pulserender.geo.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Command-queue geometry submission for Minecraft 1.21.11. */
public final class PulseCommandGeoRenderer {
    public static boolean render(CosmeticEntry entry, PoseStack matrices,
                                 SubmitNodeCollector queue, int light,
                                 boolean gliding, boolean swimming, boolean sneaking,
                                 boolean moving, float timeSeconds) {
        PulseSourceModel source = PulseSourceModelLoader.get(entry);
        if (source == null || entry.textureId() == null) return false;
        source.resetBones();
        String animationName = source.chooseAnimation(gliding, swimming, sneaking, moving);
        if (animationName != null) {
            PulseSourceModel.AnimationData animation = source.animations.get(animationName);
            if (animation != null) PulseGeoRenderer.applyAnimation(source, animation, timeSeconds);
        }

        matrices.pushPose();
        matrices.mulPose(Axis.ZP.rotationDegrees(180.0f));
        matrices.translate(source.x, source.y, source.z);
        if (source.yaw != 0f) matrices.mulPose(Axis.YP.rotationDegrees(source.yaw));
        if (source.pitch != 0f) matrices.mulPose(Axis.XP.rotationDegrees(source.pitch));
        if (source.roll != 0f) matrices.mulPose(Axis.ZP.rotationDegrees(source.roll));
        matrices.scale(source.scale, source.scale, source.scale);
        RenderType layer = VersionCompat.entityCutoutNoCull(entry.textureId());
        for (GeoBone bone : source.model.topLevelBones) submitBone(bone, matrices, queue, layer, light);
        matrices.popPose();
        return true;
    }

    public static boolean renderPet(CosmeticEntry entry, PoseStack matrices,
                                    SubmitNodeCollector queue, int light,
                                    boolean gliding, boolean swimming, boolean sneaking,
                                    boolean moving, float timeSeconds) {
        PulseSourceModel source = PulseSourceModelLoader.get(entry);
        if (source == null || entry.textureId() == null) return false;
        source.resetBones();
        String animationName = source.chooseAnimation(gliding, swimming, sneaking, moving);
        if (animationName != null) {
            PulseSourceModel.AnimationData animation = source.animations.get(animationName);
            if (animation != null) PulseGeoRenderer.applyAnimation(source, animation, timeSeconds);
        }

        matrices.pushPose();
        matrices.mulPose(Axis.ZP.rotationDegrees(180.0f));
        if (source.yaw != 0f) matrices.mulPose(Axis.YP.rotationDegrees(source.yaw));
        if (source.pitch != 0f) matrices.mulPose(Axis.XP.rotationDegrees(source.pitch));
        if (source.roll != 0f) matrices.mulPose(Axis.ZP.rotationDegrees(source.roll));
        matrices.scale(source.scale, source.scale, source.scale);
        if (!source.model.topLevelBones.isEmpty()) {
            GeoBone root = source.model.topLevelBones.getFirst();
            float px = root.getPivotX() / 16.0f;
            float py = root.getPivotY() / 16.0f;
            float pz = root.getPivotZ() / 16.0f;
            matrices.translate(px, py, pz);
            matrices.mulPose(Axis.YP.rotationDegrees(180.0f));
            matrices.scale(1.0f, -1.0f, 1.0f);
            matrices.translate(-px, -py, -pz);
        } else {
            matrices.mulPose(Axis.YP.rotationDegrees(180.0f));
            matrices.scale(1.0f, -1.0f, 1.0f);
        }
        RenderType layer = VersionCompat.entityCutoutNoCull(entry.textureId());
        for (GeoBone bone : source.model.topLevelBones) submitBone(bone, matrices, queue, layer, light);
        matrices.popPose();
        return true;
    }

    private static void submitBone(GeoBone bone, PoseStack matrices,
                                   SubmitNodeCollector queue, RenderType layer, int light) {
        if (bone.isHidden) return;
        matrices.pushPose();
        GeckoRenderHelper.translate(bone, matrices);
        GeckoRenderHelper.moveToPivot(bone, matrices);
        GeckoRenderHelper.rotate(bone, matrices);
        GeckoRenderHelper.scale(bone, matrices);
        GeckoRenderHelper.moveBackFromPivot(bone, matrices);
        for (GeoCube cube : bone.childCubes) submitCube(cube, matrices, queue, layer, light);
        for (GeoBone child : bone.childBones) submitBone(child, matrices, queue, layer, light);
        matrices.popPose();
    }

    private static void submitCube(GeoCube cube, PoseStack matrices,
                                   SubmitNodeCollector queue, RenderType layer, int light) {
        matrices.pushPose();
        GeckoRenderHelper.moveToPivot(cube, matrices);
        GeckoRenderHelper.rotate(cube, matrices);
        GeckoRenderHelper.moveBackFromPivot(cube, matrices);
        queue.submitCustomGeometry(matrices, layer, (entry, consumer) -> emitCube(cube, entry, consumer, light));
        matrices.popPose();
    }

    private static void emitCube(GeoCube cube, PoseStack.Pose entry,
                                 VertexConsumer consumer, int light) {
        Matrix4f positionMatrix = entry.pose();
        Matrix3f normalMatrix = entry.normal();
        for (GeoQuad quad : cube.quads) {
            if (quad == null) continue;
            Vector3f normal = new Vector3f(quad.normal.getX(), quad.normal.getY(), quad.normal.getZ());
            normalMatrix.transform(normal);
            float nx = normal.x(), ny = normal.y(), nz = normal.z();
            if ((cube.size.getY() == 0.0F || cube.size.getZ() == 0.0F) && nx < 0.0F) nx = -nx;
            if ((cube.size.getX() == 0.0F || cube.size.getZ() == 0.0F) && ny < 0.0F) ny = -ny;
            if ((cube.size.getX() == 0.0F || cube.size.getY() == 0.0F) && nz < 0.0F) nz = -nz;
            for (GeoVertex vertex : quad.vertices) {
                consumer.addVertex(positionMatrix, vertex.position.getX(), vertex.position.getY(), vertex.position.getZ())
                        .setColor(255, 255, 255, 255).setUv(vertex.textureU, vertex.textureV)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
            }
        }
    }

    private PulseCommandGeoRenderer() { }
}
