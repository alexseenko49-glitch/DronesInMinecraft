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
 * Quadcopter model, texture 64x32 ({@code textures/entity/drone.png}).
 *
 * <p>Model space is the usual entity space: pixels, Y points down, the ground is at Y = 24
 * (the renderer flips with scale(-1, -1, 1) and translates by 1.501 like vanilla living entities),
 * the front (camera) is -Z.
 *
 * <pre>
 * part           size     uv       notes
 * body           6x2x6    (0,0)    y 22..24
 * camera         2x2x1    (0,8)    front face of the body, z -4..-3
 * arm_x / arm_z  8x1x1    (0,12)   on top of the body (y 21..22), rotated +-45 deg (X-frame)
 * motor_*        2x2x2    (28,0)   at the 4 arm ends (+-2.83, +-2.83), y 20..22
 * propeller_*    pivot on top of each motor (y 19.9), spins around Y
 *   blade_a      5x0x1    (28,8)
 *   blade_b      1x0x5    (28,10)
 * led_front_*    1x1x1    (44,0)   red, in front of the front motors
 * led_back_*     1x1x1    (48,0)   green, behind the back motors
 * </pre>
 */
public class DroneEntityModel extends EntityModel<DroneEntityRenderState> {
	public static final EntityModelLayer LAYER = new EntityModelLayer(Identifier.of(DronesInMinecraft.MOD_ID, "drone"), "main");

	/** Distance of a motor from the centre along X and Z: arm half-length 4 at 45 degrees. */
	private static final float MOTOR_OFFSET = 4.0F * (float) Math.sqrt(0.5);

	private static final String[] CORNERS = {"front_left", "front_right", "back_left", "back_right"};
	private static final float[][] CORNER_SIGNS = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};

	private final ModelPart[] propellers = new ModelPart[4];

	public DroneEntityModel(ModelPart root) {
		super(root);
		for (int i = 0; i < CORNERS.length; i++) {
			this.propellers[i] = root.getChild("propeller_" + CORNERS[i]);
		}
	}

	public static TexturedModelData getTexturedModelData() {
		ModelData modelData = new ModelData();
		ModelPartData root = modelData.getRoot();

		root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-3.0F, 22.0F, -3.0F, 6.0F, 2.0F, 6.0F), ModelTransform.NONE);
		root.addChild("camera", ModelPartBuilder.create().uv(0, 8).cuboid(-1.0F, 22.0F, -4.0F, 2.0F, 2.0F, 1.0F), ModelTransform.NONE);

		float quarter = (float) (Math.PI / 4.0);
		root.addChild("arm_x", ModelPartBuilder.create().uv(0, 12).cuboid(-4.0F, -0.5F, -0.5F, 8.0F, 1.0F, 1.0F),
			ModelTransform.of(0.0F, 21.5F, 0.0F, 0.0F, quarter, 0.0F));
		root.addChild("arm_z", ModelPartBuilder.create().uv(0, 12).cuboid(-4.0F, -0.5F, -0.5F, 8.0F, 1.0F, 1.0F),
			ModelTransform.of(0.0F, 21.5F, 0.0F, 0.0F, -quarter, 0.0F));

		for (int i = 0; i < CORNERS.length; i++) {
			String corner = CORNERS[i];
			float x = CORNER_SIGNS[i][0] * MOTOR_OFFSET;
			float z = CORNER_SIGNS[i][1] * MOTOR_OFFSET;
			boolean front = CORNER_SIGNS[i][1] < 0;

			root.addChild("motor_" + corner, ModelPartBuilder.create().uv(28, 0).cuboid(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F),
				ModelTransform.origin(x, 21.0F, z));

			// Slightly above the motor top (y = 20) to avoid z-fighting.
			ModelPartData propeller = root.addChild("propeller_" + corner, ModelPartBuilder.create(), ModelTransform.origin(x, 19.9F, z));
			propeller.addChild("blade_a", ModelPartBuilder.create().uv(28, 8).cuboid(-2.5F, 0.0F, -0.5F, 5.0F, 0.0F, 1.0F), ModelTransform.NONE);
			propeller.addChild("blade_b", ModelPartBuilder.create().uv(28, 10).cuboid(-0.5F, 0.0F, -2.5F, 1.0F, 0.0F, 5.0F), ModelTransform.NONE);

			// LEDs on the outer (front/back) face of the motor, lower half.
			float ledZ = front ? z - 1.0F - 1.0F : z + 1.0F;
			root.addChild("led_" + corner, ModelPartBuilder.create().uv(front ? 44 : 48, 0).cuboid(x - 0.5F, 21.0F, ledZ, 1.0F, 1.0F, 1.0F),
				ModelTransform.NONE);
		}

		return TexturedModelData.of(modelData, 64, 32);
	}

	@Override
	public void setAngles(DroneEntityRenderState state) {
		super.setAngles(state);
		for (int i = 0; i < this.propellers.length; i++) {
			// Diagonal pairs spin in opposite directions, like a real quadcopter.
			boolean clockwise = i == 0 || i == 3;
			this.propellers[i].yaw = clockwise ? state.propellerAngle : -state.propellerAngle;
		}
	}
}
