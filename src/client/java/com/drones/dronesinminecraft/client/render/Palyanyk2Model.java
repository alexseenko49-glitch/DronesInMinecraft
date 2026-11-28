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
 * Palyanyk-2 plane, texture 256x256 ({@code textures/entity/palyanyk_2.png}).
 * Model space: pixels, Y down, front (nose) = -Z, the ground is Y = 24 (like vanilla models).
 *
 * <pre>
 * part          size       uv         min corner
 * fuselage      8x8x96     (0,0)      (-4, 9, -48)      z -48..48, 7 px above the ground
 * nose          6x6x8      (0,104)    (-3, 10, -56)     in front of the fuselage
 * canopy        6x4x14     (32,104)   (-3, 5, -31)      on top, 1/4 from the front (cockpit, z = -24)
 * wing          48x2x14    (0,124)    (-24, 15, -23)    low, 1/3 from the front
 * stabilizer    20x1x8     (0,142)    (-10, 10, 40)     at the tail
 * fin           1x12x10    (60,142)   (-0.5, -3, 38)    vertical, on top of the tail
 * prop_hub      2x2x2      (128,124)  (-1, 12, -58)
 * propeller     pivot (0, 13, -58.1), spins around Z
 *   blade_a     1x14x0     (140,124)
 *   blade_b     14x1x0     (144,124)
 * wheel_*       2x3x3      (128,142)  two under the wings (x = +-8, z = -17.5), one under the tail (z = 42)
 * strut_*       1x4x1      (140,142)  on top of each wheel
 * </pre>
 */
public class Palyanyk2Model extends EntityModel<Palyanyk2RenderState> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.of(DronesInMinecraft.MOD_ID, "palyanyk_2"), "main");

	private final ModelPart propeller;

	public Palyanyk2Model(ModelPart root) {
		super(root);
		this.propeller = root.getChild("propeller");
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData modelData = new ModelData();
		ModelPartData root = modelData.getRoot();
		root.addChild("fuselage", ModelPartBuilder.create().uv(0, 0).cuboid(-4.0F, 9.0F, -48.0F, 8.0F, 8.0F, 96.0F), ModelTransform.NONE);
		root.addChild("nose", ModelPartBuilder.create().uv(0, 104).cuboid(-3.0F, 10.0F, -56.0F, 6.0F, 6.0F, 8.0F), ModelTransform.NONE);
		root.addChild("canopy", ModelPartBuilder.create().uv(32, 104).cuboid(-3.0F, 5.0F, -31.0F, 6.0F, 4.0F, 14.0F), ModelTransform.NONE);
		root.addChild("wing", ModelPartBuilder.create().uv(0, 124).cuboid(-24.0F, 15.0F, -23.0F, 48.0F, 2.0F, 14.0F), ModelTransform.NONE);
		root.addChild("stabilizer", ModelPartBuilder.create().uv(0, 142).cuboid(-10.0F, 10.0F, 40.0F, 20.0F, 1.0F, 8.0F), ModelTransform.NONE);
		root.addChild("fin", ModelPartBuilder.create().uv(60, 142).cuboid(-0.5F, -3.0F, 38.0F, 1.0F, 12.0F, 10.0F), ModelTransform.NONE);
		root.addChild("prop_hub", ModelPartBuilder.create().uv(128, 124).cuboid(-1.0F, 12.0F, -58.0F, 2.0F, 2.0F, 2.0F), ModelTransform.NONE);

		ModelPartData propeller = root.addChild("propeller", ModelPartBuilder.create(), ModelTransform.origin(0.0F, 13.0F, -58.1F));
		propeller.addChild("blade_a", ModelPartBuilder.create().uv(140, 124).cuboid(-0.5F, -7.0F, 0.0F, 1.0F, 14.0F, 0.0F), ModelTransform.NONE);
		propeller.addChild("blade_b", ModelPartBuilder.create().uv(144, 124).cuboid(-7.0F, -0.5F, 0.0F, 14.0F, 1.0F, 0.0F), ModelTransform.NONE);

		float[][] wheels = {{-8.0F, -17.5F}, {8.0F, -17.5F}, {0.0F, 42.0F}};
		String[] names = {"left", "right", "tail"};
		for (int i = 0; i < wheels.length; i++) {
			float x = wheels[i][0];
			float z = wheels[i][1];
			root.addChild("wheel_" + names[i], ModelPartBuilder.create().uv(128, 142).cuboid(x - 1.0F, 21.0F, z, 2.0F, 3.0F, 3.0F), ModelTransform.NONE);
			root.addChild("strut_" + names[i], ModelPartBuilder.create().uv(140, 142).cuboid(x - 0.5F, 17.0F, z + 1.0F, 1.0F, 4.0F, 1.0F), ModelTransform.NONE);
		}
		return TexturedModelData.of(modelData, 256, 256);
	}

	@Override
	public void setAngles(Palyanyk2RenderState state) {
		super.setAngles(state);
		this.propeller.roll = state.propellerAngle;
	}
}
