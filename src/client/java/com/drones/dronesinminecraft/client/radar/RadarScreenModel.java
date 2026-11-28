package com.drones.dronesinminecraft.client.radar;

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
 * Radar screen on a stand, texture 128x64 ({@code textures/entity/radar_screen.png}).
 * Model space: pixels, Y down, ground at Y = 24, front (screen) = -Z.
 *
 * <pre>
 * part    size      uv        position
 * frame   40x32x4   (0,0)     x -20..20, y -16..16, z -2..2   (bottom 8 px above the ground)
 * leg     4x8x4     (92,0)    y 14..22 under the frame centre
 * foot    16x2x8    (0,38)    y 22..24 on the ground
 * </pre>
 */
public class RadarScreenModel extends EntityModel<RadarScreenRenderState> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.of(DronesInMinecraft.MOD_ID, "radar_screen"), "main");

	public RadarScreenModel(ModelPart root) {
		super(root);
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData modelData = new ModelData();
		ModelPartData root = modelData.getRoot();
		root.addChild("frame", ModelPartBuilder.create().uv(0, 0).cuboid(-20.0F, -16.0F, -2.0F, 40.0F, 32.0F, 4.0F), ModelTransform.NONE);
		root.addChild("leg", ModelPartBuilder.create().uv(92, 0).cuboid(-2.0F, 14.0F, -2.0F, 4.0F, 8.0F, 4.0F), ModelTransform.NONE);
		root.addChild("foot", ModelPartBuilder.create().uv(0, 38).cuboid(-8.0F, 22.0F, -4.0F, 16.0F, 2.0F, 8.0F), ModelTransform.NONE);
		return TexturedModelData.of(modelData, 128, 64);
	}
}
