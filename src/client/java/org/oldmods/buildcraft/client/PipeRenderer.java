package org.oldmods.buildcraft.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.oldmods.buildcraft.transport.PipeBlockEntity;

public final class PipeRenderer implements BlockEntityRenderer<PipeBlockEntity, PipeRenderer.State> {
    private final ItemModelResolver models;

    public PipeRenderer(BlockEntityRendererProvider.Context context) { models = context.itemModelResolver(); }

    public static final class State extends BlockEntityRenderState {
        private final List<Packet> packets = new ArrayList<>();
    }

    private record Packet(ItemStackRenderState model, Vec3 offset) { }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(PipeBlockEntity pipe, State state, float delta, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(pipe, state, delta, camera, overlay);
        state.packets.clear();
        double elapsed = Math.clamp(pipe.getLevel().getGameTime() - pipe.syncTime() + delta, 0, 4);
        for (var packet : pipe.travellingItems()) {
            double progress = Math.min(packet.outgoing == null ? 0.5 : 1, packet.progress + elapsed * packet.speed);
            Direction side = progress <= 0.5 || packet.outgoing == null ? packet.incoming : packet.outgoing;
            double distance = Math.abs(progress - 0.5);
            ItemStackRenderState item = new ItemStackRenderState();
            models.updateForTopItem(item, packet.stack, ItemDisplayContext.FIXED, pipe.getLevel(), null, 0);
            state.packets.add(new Packet(item, new Vec3(0.5 + side.getStepX() * distance,
                    0.5 + side.getStepY() * distance, 0.5 + side.getStepZ() * distance)));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector queue, CameraRenderState camera) {
        for (Packet packet : state.packets) {
            pose.pushPose();
            pose.translate(packet.offset.x, packet.offset.y, packet.offset.z);
            pose.scale(0.3F, 0.3F, 0.3F);
            packet.model.submit(pose, queue, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
