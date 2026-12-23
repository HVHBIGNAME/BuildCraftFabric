package org.oldmods.buildcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.oldmods.buildcraft.builders.QuarryArea;
import org.oldmods.buildcraft.builders.QuarryBlockEntity;

public final class QuarryRenderer implements BlockEntityRenderer<QuarryBlockEntity, QuarryRenderer.State> {
    private final ItemModelResolver models;
    public QuarryRenderer(BlockEntityRendererProvider.Context context) { models = context.itemModelResolver(); }

    public static final class State extends BlockEntityRenderState {
        private final ItemStackRenderState beam = new ItemStackRenderState();
        private final ItemStackRenderState drill = new ItemStackRenderState();
        private QuarryArea area;
        private Vec3 target;
        private float angle;
    }

    @Override public State createRenderState() { return new State(); }
    @Override public boolean shouldRenderOffScreen() { return true; }
    @Override public int getViewDistance() { return 192; }

    @Override
    public void extractRenderState(QuarryBlockEntity quarry, State state, float delta, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(quarry, state, delta, camera, overlay);
        state.lightCoords = LightCoordsUtil.getLightCoords(quarry.getLevel(), quarry.getBlockPos().above());
        state.area = quarry.finished() ? null : quarry.area();
        if (state.area == null) return;
        state.target = Vec3.atCenterOf(state.area.position(quarry.cursor())).subtract(Vec3.atLowerCornerOf(quarry.getBlockPos()));
        state.angle = (quarry.getLevel().getGameTime() % 90 + delta) * 4;
        models.updateForTopItem(state.beam, new ItemStack(Items.IRON_BLOCK), ItemDisplayContext.NONE, quarry.getLevel(), null, 0);
        models.updateForTopItem(state.drill, new ItemStack(Items.DIAMOND_PICKAXE), ItemDisplayContext.FIXED, quarry.getLevel(), null, 0);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector queue, CameraRenderState camera) {
        if (state.area == null) return;
        double top = state.area.topY() + 4.5 - state.blockPos.getY();
        double middleX = (state.area.minX() + state.area.maxX() + 1) / 2.0 - state.blockPos.getX();
        double middleZ = (state.area.minZ() + state.area.maxZ() + 1) / 2.0 - state.blockPos.getZ();
        beam(state, pose, queue, middleX, top, state.target.z, state.area.width() + 2, 0.18, 0.18);
        beam(state, pose, queue, state.target.x, top + 0.15, middleZ, 0.18, 0.18, state.area.depth() + 2);
        double length = Math.max(0.25, top - state.target.y);
        beam(state, pose, queue, state.target.x, top - length / 2, state.target.z, 0.16, length, 0.16);
        pose.pushPose();
        pose.translate(state.target.x, state.target.y + 0.35, state.target.z);
        pose.rotateDegrees(Axis.YP, state.angle);
        state.drill.submit(pose, queue, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    private static void beam(State state, PoseStack pose, SubmitNodeCollector queue,
                             double x, double y, double z, double width, double height, double depth) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale((float) width, (float) height, (float) depth);
        state.beam.submit(pose, queue, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
