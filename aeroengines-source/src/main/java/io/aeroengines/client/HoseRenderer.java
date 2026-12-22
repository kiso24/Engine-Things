package io.aeroengines.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.aeroengines.AeroEngines;
import io.aeroengines.HoseConnectorBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** A sagging six-sided tube from the output connector, through its hooks, to the input. */
public class HoseRenderer implements BlockEntityRenderer<HoseConnectorBlockEntity> {
    private static final ResourceLocation TEXTURE = AeroEngines.id("textures/block/hose.png");
    private static final int PIECES = 12, SIDES = 6;
    private static final double RADIUS = 1.5 / 16;

    public HoseRenderer(BlockEntityRendererProvider.Context context) {}

    private static List<BlockPos> route(HoseConnectorBlockEntity be) {
        List<BlockPos> route = new ArrayList<>();
        route.add(be.getBlockPos());
        route.addAll(be.hooks());
        route.add(be.partner());
        return route;
    }

    @Override
    public void render(HoseConnectorBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (be.partner() == null || !be.isOutput()) return;
        VertexConsumer out = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        List<BlockPos> route = route(be);
        for (int i = 0; i + 1 < route.size(); i++) {
            Vec3 a = Vec3.atCenterOf(route.get(i)), b = Vec3.atCenterOf(route.get(i + 1));
            double sag = Math.min(0.8, a.distanceTo(b) * 0.06);
            Vec3[] previous = null;
            for (int p = 0; p <= PIECES; p++) {
                double t = p / (double) PIECES;
                Vec3 point = a.lerp(b, t).subtract(0, sag * 4 * t * (1 - t), 0);
                Vec3 along = b.subtract(a).add(0, -sag * 4 * (1 - 2 * t), 0).normalize();
                Vec3 side = along.cross(Math.abs(along.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
                Vec3 up = side.cross(along);
                Vec3[] ring = new Vec3[SIDES];
                for (int s = 0; s < SIDES; s++) {
                    double angle = 2 * Math.PI * s / SIDES;
                    ring[s] = point.add(side.scale(Math.cos(angle) * RADIUS)).add(up.scale(Math.sin(angle) * RADIUS));
                }
                if (previous != null) {
                    int packed = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(point));
                    Vec3 centre = point.subtract(origin);
                    for (int s = 0; s < SIDES; s++) {
                        int n = (s + 1) % SIDES;
                        Vec3 normal = ring[s].add(ring[n]).scale(0.5).subtract(point).normalize();
                        vertex(out, pose, previous[s].subtract(origin), 0, 0, normal, packed);
                        vertex(out, pose, previous[n].subtract(origin), 0, 0.25f, normal, packed);
                        vertex(out, pose, ring[n].subtract(origin), 1, 0.25f, normal, packed);
                        vertex(out, pose, ring[s].subtract(origin), 1, 0, normal, packed);
                    }
                }
                previous = ring;
            }
        }
    }

    private static void vertex(VertexConsumer out, PoseStack pose, Vec3 p, float u, float v, Vec3 n, int light) {
        out.addVertex(pose.last(), (float) p.x, (float) p.y, (float) p.z)
                .setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
    }

    @Override
    public boolean shouldRenderOffScreen(HoseConnectorBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(HoseConnectorBlockEntity be) {
        AABB box = new AABB(be.getBlockPos());
        if (be.partner() != null)
            for (BlockPos pos : route(be)) box = box.minmax(new AABB(pos));
        return box.inflate(1);
    }
}
