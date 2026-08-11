package dev.pulse.cosmetics.pulserender;

import dev.pulse.cosmetics.pulserender.PulseSourceModel.AnimationData;
import dev.pulse.cosmetics.pulserender.PulseSourceModel.BoneAnimationData;
import dev.pulse.cosmetics.pulserender.geo.GeoBone;

/** Animation evaluation shared by the 26.2 command-queue renderer. */
public final class PulseGeoRenderer {
    static void applyAnimation(PulseSourceModel source, AnimationData animation, float timeSeconds) {
        float t = animation.loop ? timeSeconds % animation.length : Math.min(timeSeconds, animation.length);
        for (var entry : animation.bones.entrySet()) {
            GeoBone bone = source.findBone(entry.getKey());
            if (bone == null) continue;
            float[] base = source.initialBoneTransforms.get(entry.getKey());
            if (base == null) base = new float[]{0, 0, 0, 0, 0, 0, 1, 1, 1};
            BoneAnimationData data = entry.getValue();
            if (!data.rotation.isEmpty()) {
                float[] v = data.rotation.sample(t, new float[]{0, 0, 0});
                bone.setRotationX(base[0] + (float) Math.toRadians(-v[0]));
                bone.setRotationY(base[1] + (float) Math.toRadians(-v[1]));
                bone.setRotationZ(base[2] + (float) Math.toRadians(v[2]));
            }
            if (!data.position.isEmpty()) {
                float[] v = data.position.sample(t, new float[]{0, 0, 0});
                bone.setPositionX(base[3] + v[0]);
                bone.setPositionY(base[4] + v[1]);
                bone.setPositionZ(base[5] + v[2]);
            }
            if (!data.scale.isEmpty()) {
                float[] v = data.scale.sample(t, new float[]{1, 1, 1});
                bone.setScaleX(base[6] * v[0]);
                bone.setScaleY(base[7] * v[1]);
                bone.setScaleZ(base[8] * v[2]);
            }
        }
    }

    private PulseGeoRenderer() { }
}
