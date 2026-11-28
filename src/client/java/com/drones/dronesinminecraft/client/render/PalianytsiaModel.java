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
 * Palianytsia cruise missile, texture 128x64 ({@code textures/entity/palianytsia.png}).
 * Model space: pixels, Y down, front = -Z, centred on the body axis at Y = 24.
 *
 * <pre>
 * part     size      uv       min corner
 * body     4x4x40    (0,0)    (-2, 22, -20)
 * nose     2x2x4     (0,44)   (-1, 23, -24)
 * wing     16x1x6    (0,52)   (-8, 23.5, -3)
 * fin      1x8x6     (92,0)   (-0.5, 14, 14)   on top of the tail
 * tail_h   12x1x5    (92,16)  (-6, 23.5, 15)
 * nozzle   2x2x2     (92,24)  (-1, 23, 20)     rendered full-bright separately
 * </pre>
 */
public class PalianytsiaModel extends EntityModel<ShahedEntityRenderState> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.of(DronesInMinecraft.MOD_ID, "palianytsia"), "main");

	private final ModelPart nozzle;

	public PalianytsiaModel(ModelPart root) {
		super(root);
		this.nozzle = root.getChild("nozzle");
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData modelData = new ModelData();
		ModelPartData root = modelData.getRoot();
		root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-2.0F, 22.0F, -20.0F, 4.0F, 4.0F, 40.0F), ModelTransform.NONE);
		root.addChild("nose", ModelPartBuilder.create().uv(0, 44).cuboid(-1.0F, 23.0F, -24.0F, 2.0F, 2.0F, 4.0F), ModelTransform.NONE);
		root.addChild("wing", ModelPartBuilder.create().uv(0, 52).cuboid(-8.0F, 23.5F, -3.0F, 16.0F, 1.0F, 6.0F), ModelTransform.NONE);
		root.addChild("fin", ModelPartBuilder.create().uv(92, 0).cuboid(-0.5F, 14.0F, 14.0F, 1.0F, 8.0F, 6.0F), ModelTransform.NONE);
		root.addChild("tail_h", ModelPartBuilder.create().uv(92, 16).cuboid(-6.0F, 23.5F, 15.0F, 12.0F, 1.0F, 5.0F), ModelTransform.NONE);
		root.addChild("nozzle", ModelPartBuilder.create().uv(92, 24).cuboid(-1.0F, 23.0F, 20.0F, 2.0F, 2.0F, 2.0F), ModelTransform.NONE);
		return TexturedModelData.of(modelData, 128, 64);
	}

	@Override
	public void setAngles(ShahedEntityRenderState state) {
		super.setAngles(state);
		// drawn separately with full brightness by the renderer
		this.nozzle.visible = false;
	}
}
