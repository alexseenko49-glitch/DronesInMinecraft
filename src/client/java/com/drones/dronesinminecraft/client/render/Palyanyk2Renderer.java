package com.drones.dronesinminecraft.client.render;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.Palyanyk2Entity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public class Palyanyk2Renderer extends EntityRenderer<Palyanyk2Entity, Palyanyk2RenderState> {
	public static final Identifier TEXTURE = Identifier.of(DronesInMinecraft.MOD_ID, "textures/entity/palyanyk_2.png");
	/** Pivot for pitch / roll: middle of the fuselage, 11 px above the ground. */
	private static final float PIVOT_Y = 11.0F / 16.0F;

	private final Palyanyk2Model model;

	public Palyanyk2Renderer(EntityRendererFactory.Context context) {
		super(context);
		this.model = new Palyanyk2Model(context.getPart(Palyanyk2Model.LAYER));
		this.shadowRadius = 1.6F;
	}

	@Override
	public Palyanyk2RenderState createRenderState() {
		return new Palyanyk2RenderState();
	}

	@Override
	public void updateRenderState(Palyanyk2Entity entity, Palyanyk2RenderState state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		Entity rider = entity.getFirstPassenger();
		MinecraftClient client = MinecraftClient.getInstance();
		float yawRate = MathHelper.wrapDegrees(entity.getYaw() - entity.lastYaw);
		if (rider != null && rider == client.player) {
			// the local pilot: the plane points where they look (no server round trip)
			state.yaw = rider.getYaw(tickProgress);
			state.pitch = entity.isOnGround() ? entity.getLerpedPitch(tickProgress)
				: MathHelper.clamp(rider.getPitch(tickProgress), Palyanyk2Entity.MIN_PITCH, Palyanyk2Entity.MAX_PITCH);
		} else {
			state.yaw = entity.getLerpedYaw(tickProgress);
			state.pitch = entity.getLerpedPitch(tickProgress);
		}
		state.roll = entity.isOnGround() ? 0.0F : MathHelper.clamp(-yawRate * 8.0F, -35.0F, 35.0F);
		float throttle = entity.getThrottle();
		state.propellerAngle = throttle > 0.01F ? (state.age * (0.6F + throttle * 2.0F)) % ((float) Math.PI * 2.0F) : 0.0F;
	}

	@Override
	public void render(Palyanyk2RenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.yaw));
		matrices.translate(0.0F, PIVOT_Y, 0.0F);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-state.pitch));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(state.roll));
		matrices.translate(0.0F, -PIVOT_Y, 0.0F);
		matrices.scale(-1.0F, -1.0F, 1.0F);
		matrices.translate(0.0F, -1.501F, 0.0F);
		queue.submitModel(this.model, state, matrices, this.model.getLayer(TEXTURE), state.light, OverlayTexture.DEFAULT_UV,
			state.outlineColor, null);
		matrices.pop();
		super.render(state, matrices, queue, cameraState);
	}
}
