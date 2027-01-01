package com.lesha_top1972.basedefense.client.entity.bedrock;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.animation.AnimationHelper;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.entity.Entity;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Основа для моделей из Blockbench: корень модели, поиск костей по имени и проигрывание
 * анимации с весом (вес 0..1 — для плавного перехода между ходьбой, бегом и ударами).
 */
public abstract class BedrockEntityModel<T extends Entity> extends SinglePartEntityModel<T> {

    protected static final float DEG = (float) (Math.PI / 180.0);
    private static final Vector3f TMP = new Vector3f();

    private final ModelPart root;

    // Baked hierarchy is fixed for this model instance. A resource reload builds a new one.
    private final ModelPart[] parts;
    private final Map<String, Optional<ModelPart>> bones = new HashMap<>();

    @Override
    public Optional<ModelPart> getChild(String name) {
        Optional<ModelPart> cached = bones.get(name);
        if (cached != null) return cached;
        // Match SinglePartEntityModel's first parent in traversal order, including missing bones.
        Optional<ModelPart> found = Optional.empty();
        if ("root".equals(name)) found = Optional.of(root);
        else for (ModelPart parent : parts) {
            if (parent.hasChild(name)) {
                found = Optional.of(parent.getChild(name));
                break;
            }
        }
        bones.put(name, found);
        return found;
    }

    protected BedrockEntityModel(ModelPart root) {
        this.root = root;
        this.parts = root.traverse().toArray(ModelPart[]::new);
    }

    @Override
    public ModelPart getPart() {
        return root;
    }

    /** Кость по имени (из .geo.json; «root» → «bone_root»). */
    protected ModelPart bone(String name) {
        return this.getChild(name).orElseThrow(() -> new IllegalStateException("Нет кости " + name));
    }

    /** Сбросить позу к исходной (вызывать в начале setAngles). */
    protected void resetPose() {
        for (ModelPart part : parts) part.resetTransform();
    }

    /** Добавить к позе анимацию в момент seconds с весом weight. */
    protected void play(BedrockAnimations.Clip clip, float seconds, float weight) {
        if (clip == null || weight <= 0.001f) {
            return;
        }
        AnimationHelper.animate(this, clip.animation(), (long) (Math.max(0f, seconds) * 1000f), weight, TMP);
    }

    protected static float clamp01(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }
}
