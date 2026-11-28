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
 * Palyanyk bomb, texture 32x32 ({@code textures/entity/palyanyk_bomb.png}). Centred on the origin, nose = -Z.
 * body 3x3x6 uv(0,0); tail_fins 5x5x1 uv(0,10) at the back.
 */
public class PalyanykBombModel extends EntityModel<ShahedEntityRenderState> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.of(DronesInMinecraft.MOD_ID, "palyanyk_bomb"), "main");

	public PalyanykBombModel(ModelPart root) {
		super(root);
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData modelData = new ModelData();
		ModelPartData root = modelData.getRoot();
		root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-1.5F, -1.5F, -3.0F, 3.0F, 3.0F, 6.0F), ModelTransform.NONE);
		root.addChild("tail_fins", ModelPartBuilder.create().uv(0, 10).cuboid(-2.5F, -2.5F, 3.0F, 5.0F, 5.0F, 1.0F), ModelTransform.NONE);
		return TexturedModelData.of(modelData, 32, 32);
	}
}
