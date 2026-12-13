package io.github.frqnny.darkenchanting.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.frqnny.darkenchanting.DarkEnchanting;
import io.github.frqnny.darkenchanting.blockentity.DarkEnchanterBlockEntity;
import io.github.frqnny.darkenchanting.blockentity.RavenDarkEnchanterBlockEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class DarkEnchanterBlockEntityRenderer implements BlockEntityRenderer<DarkEnchanterBlockEntity, DarkEnchanterBlockEntityRenderer.BookRenderState> {
    // Added to the block atlas by assets/minecraft/atlases/blocks.json
    public static final Identifier BOOK_ID = DarkEnchanting.id("entity/book1");
    public static final Identifier RAVEN_BOOK_ID = DarkEnchanting.id("entity/raven_book");
    private static final SpriteId BOOK_TEX = Sheets.BLOCK_ENTITIES_MAPPER.apply(DarkEnchanting.id("book1"));
    private static final SpriteId RAVEN_BOOK_TEX = Sheets.BLOCK_ENTITIES_MAPPER.apply(DarkEnchanting.id("raven_book"));
    private final SpriteGetter sprites;
    private final BookModel book;

    public DarkEnchanterBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {
        this.sprites = ctx.sprites();
        this.book = new BookModel(ctx.bakeLayer(ModelLayers.BOOK));
    }

    @Override
    public BookRenderState createRenderState() {
        return new BookRenderState();
    }

    @Override
    public void extractRenderState(DarkEnchanterBlockEntity blockEntity, BookRenderState state, float partialTicks,
                                   Vec3 cameraPosition, @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.time = (float) blockEntity.ticks + partialTicks;
        state.flip = Mth.lerp(partialTicks, blockEntity.pageAngle, blockEntity.nextPageAngle);
        state.open = Mth.lerp(partialTicks, blockEntity.pageTurningSpeed, blockEntity.nextPageTurningSpeed);
        state.raven = blockEntity instanceof RavenDarkEnchanterBlockEntity;

        float bookRotationChange = blockEntity.bookRotation - blockEntity.bookRotationPrev;
        while (bookRotationChange >= (float) Math.PI) {
            bookRotationChange -= (float) (Math.PI * 2);
        }
        while (bookRotationChange < (float) -Math.PI) {
            bookRotationChange += (float) (Math.PI * 2);
        }
        state.yRot = blockEntity.bookRotationPrev + bookRotationChange * partialTicks;
    }

    @Override
    public void submit(BookRenderState state, PoseStack matrices, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        matrices.pushPose();
        matrices.translate(0.5F, 0.75F, 0.5F);
        matrices.translate(0.0F, 0.1F + Mth.sin(state.time * 0.1F) * 0.01F, 0.0F);
        matrices.mulPose(Axis.YP.rotation(-state.yRot));
        matrices.mulPose(Axis.ZP.rotationDegrees(80.0F));
        float m = Mth.frac(state.flip + 0.25F) * 1.6F - 0.3F;
        float n = Mth.frac(state.flip + 0.75F) * 1.6F - 0.3F;
        BookModel.State bookState = BookModel.State.forAnimation(state.time, Mth.clamp(m, 0.0F, 1.0F), Mth.clamp(n, 0.0F, 1.0F), state.open);
        SpriteId sprite = state.raven ? RAVEN_BOOK_TEX : BOOK_TEX;
        submitNodeCollector.submitModel(
                this.book, bookState, matrices, state.lightCoords, OverlayTexture.NO_OVERLAY, -1, sprite, this.sprites, 0, state.breakProgress
        );
        matrices.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(DarkEnchanterBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0D, pos.getY() + 1.5D, pos.getZ() + 1.0D);
    }

    public static class BookRenderState extends BlockEntityRenderState {
        public float time;
        public float flip;
        public float open;
        public float yRot;
        public boolean raven;
    }
}
