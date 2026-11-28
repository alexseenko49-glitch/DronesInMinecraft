package com.drones.dronesinminecraft.client.render;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;

/** Flak shell, texture 16x16 ({@code textures/entity/pvo_shell.png}): one 2x2x4 cuboid at uv (0,0), centred, along Z. */
public class PvoShellModel extends EntityModel<PvoShellRenderState> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.of(DronesInMinecraft.MOD_ID, "pvo_shell"), "main");

	public PvoShellModel(ModelPart root) {
		super(root);
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData modelData = new ModelData();
		modelData.getRoot().addChild("shell", ModelPartBuilder.create().uv(0, 0).cuboid(-1.0F, -1.0F, -2.0F, 2.0F, 2.0F, 4.0F),
			ModelTransform.NONE);
		return TexturedModelData.of(modelData, 16, 16);
	}
}
