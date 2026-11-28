package com.drones.dronesinminecraft.client.render;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.ShahedEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** Renders the Shahed and (with its own texture) the Autonomous Shahed, which shares the airframe. */
public class ShahedEntityRenderer<T extends ShahedEntity> extends EntityRenderer<T, ShahedEntityRenderState> {
	public static final Identifier TEXTURE = Identifier.of(DronesInMinecraft.MOD_ID, "textures/entity/shahed.png");
	public static final Identifier AUTONOMOUS_TEXTURE = Identifier.of(DronesInMinecraft.MOD_ID, "textures/entity/autonomous_shahed.png");
	/** 34 px model * 1.2 / 16 = ~2.5 blocks. */
	private static final float SCALE = 1.2F;
	private static final float PROPELLER_SPEED = 2.2F;

	private final ShahedEntityModel model;
	private final Identifier texture;

	public ShahedEntityRenderer(EntityRendererFactory.Context context) {
		this(context, TEXTURE);
	}

	public ShahedEntityRenderer(EntityRendererFactory.Context context, Identifier texture) {
		super(context);
		this.texture = texture;
		this.model = new ShahedEntityModel(context.getPart(ShahedEntityModel.LAYER));
		this.shadowRadius = 1.0F;
	}

	@Override
	public ShahedEntityRenderState createRenderState() {
		return new ShahedEntityRenderState();
	}

	@Override
	public void updateRenderState(T entity, ShahedEntityRenderState state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.yaw = entity.getLerpedYaw(tickProgress);
		state.pitch = entity.getLerpedPitch(tickProgress);
		state.flying = entity.isControlled() || entity.isFlying() || !entity.isOnGround();
		state.propellerAngle = state.flying ? (state.age * PROPELLER_SPEED) % ((float) Math.PI * 2.0F) : 0.0F;
	}

	@Override
	public void render(ShahedEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.yaw));
		// pivot around the middle of the 0.8 block hitbox; positive pitch = nose down
		matrices.translate(0.0F, 0.4F, 0.0F);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-state.pitch));
		matrices.scale(SCALE, SCALE, SCALE);
		matrices.scale(-1.0F, -1.0F, 1.0F);
		matrices.translate(0.0F, -1.5F, 0.0F); // model y = 24 (fuselage axis) -> pivot
		queue.submitModel(this.model, state, matrices, this.model.getLayer(this.texture), state.light, OverlayTexture.DEFAULT_UV,
			state.outlineColor, null);
		matrices.pop();
		super.render(state, matrices, queue, cameraState);
	}
}
