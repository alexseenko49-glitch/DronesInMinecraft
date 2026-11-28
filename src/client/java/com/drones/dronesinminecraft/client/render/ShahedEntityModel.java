package com.drones.dronesinminecraft.client.render;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;

/**
 * Shahed model, texture 128x128 ({@code textures/entity/shahed.png}).
 *
 * <p>Model space: pixels, Y down, front (nose) = -Z. Unlike the drone, the model is centred on Y = 24
 * (the fuselage axis); the renderer moves that point to the middle of the hitbox and scales by 1.2.
 *
 * <pre>
 * part            size      uv       position (min corner)
 * fuselage        5x5x30    (0,0)    (-2.5, 21.5, -14)   z -14..16
 * nose            3x3x4     (0,36)   (-1.5, 22.5, -18)   in front of the fuselage
 * wing_root       34x1x12   (0,44)   (-17, 23.5, 4)      z 4..16 (flush with the fuselage rear)
 * wing_mid        24x1x8    (0,58)   (-12, 23.5, -4)     z -4..4
 * wing_front      14x1x6    (0,68)   (-7, 23.5, -10)     z -10..-4
 * winglet_left    1x8x8     (72,0)   (-17, 20, 8)        vertical, at the wing_root tip
 * winglet_right   1x8x8     (72,0)   (16, 20, 8)
 * prop_hub        2x2x2     (72,18)  (-1, 23, 16)        behind the fuselage
 * propeller       pivot (0, 24, 18.1), spins around Z
 *   blade_a       1x10x0    (82,18)
 *   blade_b       10x1x0    (86,18)
 * </pre>
 */
public class ShahedEntityModel extends EntityModel<ShahedEntityRenderState> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.of(DronesInMinecraft.MOD_ID, "shahed"), "main");

	private final ModelPart propeller;

	public ShahedEntityModel(ModelPart root) {
		super(root);
		this.propeller = root.getChild("propeller");
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData modelData = new ModelData();
		ModelPartData root = modelData.getRoot();

		root.addChild("fuselage", ModelPartBuilder.create().uv(0, 0).cuboid(-2.5F, 21.5F, -14.0F, 5.0F, 5.0F, 30.0F), ModelTransform.NONE);
		root.addChild("nose", ModelPartBuilder.create().uv(0, 36).cuboid(-1.5F, 22.5F, -18.0F, 3.0F, 3.0F, 4.0F), ModelTransform.NONE);
		root.addChild("wing_root", ModelPartBuilder.create().uv(0, 44).cuboid(-17.0F, 23.5F, 4.0F, 34.0F, 1.0F, 12.0F), ModelTransform.NONE);
		root.addChild("wing_mid", ModelPartBuilder.create().uv(0, 58).cuboid(-12.0F, 23.5F, -4.0F, 24.0F, 1.0F, 8.0F), ModelTransform.NONE);
		root.addChild("wing_front", ModelPartBuilder.create().uv(0, 68).cuboid(-7.0F, 23.5F, -10.0F, 14.0F, 1.0F, 6.0F), ModelTransform.NONE);
		root.addChild("winglet_left", ModelPartBuilder.create().uv(72, 0).cuboid(-17.0F, 20.0F, 8.0F, 1.0F, 8.0F, 8.0F), ModelTransform.NONE);
		root.addChild("winglet_right", ModelPartBuilder.create().uv(72, 0).cuboid(16.0F, 20.0F, 8.0F, 1.0F, 8.0F, 8.0F), ModelTransform.NONE);
		root.addChild("prop_hub", ModelPartBuilder.create().uv(72, 18).cuboid(-1.0F, 23.0F, 16.0F, 2.0F, 2.0F, 2.0F), ModelTransform.NONE);

		ModelPartData propeller = root.addChild("propeller", ModelPartBuilder.create(), ModelTransform.origin(0.0F, 24.0F, 18.1F));
		propeller.addChild("blade_a", ModelPartBuilder.create().uv(82, 18).cuboid(-0.5F, -5.0F, 0.0F, 1.0F, 10.0F, 0.0F), ModelTransform.NONE);
		propeller.addChild("blade_b", ModelPartBuilder.create().uv(86, 18).cuboid(-5.0F, -0.5F, 0.0F, 10.0F, 1.0F, 0.0F), ModelTransform.NONE);

		return TexturedModelData.of(modelData, 128, 128);
	}

	@Override
	public void setAngles(ShahedEntityRenderState state) {
		super.setAngles(state);
		this.propeller.roll = state.propellerAngle;
	}
}
