package dev.clockwork.util;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.Matrix4f;

/** Minecraft 1.21.11 render helpers for ESP boxes. */
public final class RenderUtil {
    private RenderUtil() {}

    private static final RenderPipeline LINES_XRAY = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation("pipeline/clock_client_lines_xray")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .build();
    private static final RenderPipeline FILL_XRAY = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation("pipeline/clock_client_fill_xray")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .build();

    private static final RenderType XRAY_LINES = RenderType.create("clock_client_lines_xray",
            RenderSetup.builder(LINES_XRAY).createRenderSetup());
    private static final RenderType XRAY_FILL = RenderType.create("clock_client_fill_xray",
            RenderSetup.builder(FILL_XRAY).createRenderSetup());
    private static final MultiBufferSource.BufferSource XRAY_BUFFERS =
            MultiBufferSource.immediate(new ByteBufferBuilder(1 << 18));

    public static void box(PoseStack matrices, MultiBufferSource vanillaBuffers, AABB box,
                           float r, float g, float b, float outlineAlpha, float fillAlpha,
                           boolean outline, boolean fill, boolean throughWalls) {
        MultiBufferSource buffers = throughWalls ? XRAY_BUFFERS : vanillaBuffers;
        if (fill && fillAlpha > 0.0f) {
            VertexConsumer consumer = buffers.getBuffer(throughWalls ? XRAY_FILL : RenderTypes.debugFilledBox());
            drawFilled(matrices.last().pose(), consumer, box, r, g, b, fillAlpha);
        }
        if (outline && outlineAlpha > 0.0f) {
            int color = argb(r, g, b, outlineAlpha);
            ShapeRenderer.renderShape(matrices, buffers.getBuffer(throughWalls ? XRAY_LINES : RenderTypes.lines()),
                    Shapes.create(box), 0.0, 0.0, 0.0, color, 1.0f);
        }
    }

    /** Flush only the private through-wall buffers; vanilla buffers are owned by Minecraft. */
    public static void flush() {
        XRAY_BUFFERS.endBatch(XRAY_FILL);
        XRAY_BUFFERS.endBatch(XRAY_LINES);
    }

    private static int argb(float r, float g, float b, float a) {
        int ai = Math.max(0, Math.min(255, Math.round(a * 255)));
        int ri = Math.max(0, Math.min(255, Math.round(r * 255)));
        int gi = Math.max(0, Math.min(255, Math.round(g * 255)));
        int bi = Math.max(0, Math.min(255, Math.round(b * 255)));
        return ai << 24 | ri << 16 | gi << 8 | bi;
    }

    private static void drawFilled(Matrix4f matrix, VertexConsumer out, AABB box,
                                   float r, float g, float b, float a) {
        float x1 = (float) box.minX, y1 = (float) box.minY, z1 = (float) box.minZ;
        float x2 = (float) box.maxX, y2 = (float) box.maxY, z2 = (float) box.maxZ;
        quad(matrix, out, x1,y1,z1, x2,y1,z1, x2,y1,z2, x1,y1,z2, r,g,b,a);
        quad(matrix, out, x1,y2,z1, x1,y2,z2, x2,y2,z2, x2,y2,z1, r,g,b,a);
        quad(matrix, out, x1,y1,z1, x1,y2,z1, x2,y2,z1, x2,y1,z1, r,g,b,a);
        quad(matrix, out, x1,y1,z2, x2,y1,z2, x2,y2,z2, x1,y2,z2, r,g,b,a);
        quad(matrix, out, x1,y1,z1, x1,y1,z2, x1,y2,z2, x1,y2,z1, r,g,b,a);
        quad(matrix, out, x2,y1,z1, x2,y2,z1, x2,y2,z2, x2,y1,z2, r,g,b,a);
    }

    private static void quad(Matrix4f matrix, VertexConsumer out,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float r, float g, float b, float a) {
        out.addVertex(matrix, ax, ay, az).setColor(r, g, b, a);
        out.addVertex(matrix, bx, by, bz).setColor(r, g, b, a);
        out.addVertex(matrix, cx, cy, cz).setColor(r, g, b, a);
        out.addVertex(matrix, dx, dy, dz).setColor(r, g, b, a);
    }
}
