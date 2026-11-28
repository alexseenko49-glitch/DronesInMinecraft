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
 * Air-defence turret model, texture 128x64 ({@code textures/entity/pvo.png}).
 * Model space like the drone: pixels, Y down, ground at Y = 24, front (barrels) = -Z.
 *
 * <pre>
 * part           size      uv       notes
 * base           22x4x22   (0,0)    static, y 20..24
 * turret         14x8x14   (0,26)   pivot (0, 20, 0), rotates by yaw, y 12..20
 *   barrels      pivot (0, -5, -5) relative to turret (absolute y 15), pitches
 *     barrel_left   2x2x16 (60,26)  x -3..-1, z -14..2 relative to the pivot
 *     barrel_right  2x2x16 (60,26)  x 1..3
 *   radar_mast   1x6x1     (96,8)   back top of the turret, absolute y 6..12, z 4.5..5.5
 *   radar        pivot (0, -14, 5) relative to turret, spins around Y
 *     radar_dish 8x6x1     (96,0)   absolute y 0..6
 * </pre>
 */
public class PvoEntityModel extends EntityModel<PvoEntityRenderState> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.of(DronesInMinecraft.MOD_ID, "pvo"), "main");

	private final ModelPart turret;
	private final ModelPart barrels;
	private final ModelPart radar;

	public PvoEntityModel(ModelPart root) {
		super(root);
		this.turret = root.getChild("turret");
		this.barrels = this.turret.getChild("barrels");
		this.radar = this.turret.getChild("radar");
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData modelData = new ModelData();
		ModelPartData root = modelData.getRoot();

		root.addChild("base", ModelPartBuilder.create().uv(0, 0).cuboid(-11.0F, 20.0F, -11.0F, 22.0F, 4.0F, 22.0F), ModelTransform.NONE);

		ModelPartData turret = root.addChild("turret", ModelPartBuilder.create().uv(0, 26).cuboid(-7.0F, -8.0F, -7.0F, 14.0F, 8.0F, 14.0F),
			ModelTransform.origin(0.0F, 20.0F, 0.0F));

		ModelPartData barrels = turret.addChild("barrels", ModelPartBuilder.create(), ModelTransform.origin(0.0F, -5.0F, -5.0F));
		barrels.addChild("barrel_left", ModelPartBuilder.create().uv(60, 26).cuboid(-3.0F, -1.0F, -14.0F, 2.0F, 2.0F, 16.0F), ModelTransform.NONE);
		barrels.addChild("barrel_right", ModelPartBuilder.create().uv(60, 26).cuboid(1.0F, -1.0F, -14.0F, 2.0F, 2.0F, 16.0F), ModelTransform.NONE);

		turret.addChild("radar_mast", ModelPartBuilder.create().uv(96, 8).cuboid(-0.5F, -14.0F, 4.5F, 1.0F, 6.0F, 1.0F), ModelTransform.NONE);
		ModelPartData radar = turret.addChild("radar", ModelPartBuilder.create(), ModelTransform.origin(0.0F, -14.0F, 5.0F));
		radar.addChild("radar_dish", ModelPartBuilder.create().uv(96, 0).cuboid(-4.0F, -6.0F, -0.5F, 8.0F, 6.0F, 1.0F), ModelTransform.NONE);

		return TexturedModelData.of(modelData, 128, 64);
	}

	@Override
	public void setAngles(PvoEntityRenderState state) {
		super.setAngles(state);
		float radians = (float) (Math.PI / 180.0);
		// The renderer only turns the whole model by 180 degrees, so the part yaw is the entity yaw.
		this.turret.yaw = state.turretYaw * radians;
		this.barrels.pitch = state.barrelPitch * radians;
		this.radar.yaw = state.radarAngle;
	}
}
