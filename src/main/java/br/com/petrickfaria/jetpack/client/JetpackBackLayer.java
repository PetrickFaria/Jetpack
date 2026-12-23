package br.com.petrickfaria.jetpack.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;

public final class JetpackBackLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    static final ContextKey<Identifier> TEXTURE =
            new ContextKey<>(Identifier.fromNamespaceAndPath("jetpack", "back_texture"));
    private final JetpackBackModel model;

    public JetpackBackLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet models) {
        super(parent);
        this.model = new JetpackBackModel(models.bakeLayer(JetpackBackModel.LAYER));
    }

    static Identifier textureFor(Identifier itemId) {
        return Identifier.fromNamespaceAndPath(itemId.getNamespace(), "textures/entity/back/" + itemId.getPath() + ".png");
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState player,
                       float headYaw, float headPitch) {
        Identifier texture = player.getRenderData(TEXTURE);
        if (texture == null) return;

        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        // The back face is +Z in the player model's local torso coordinates.
        pose.translate(0.0D, 0.0D, 0.12D);
        model.submit(pose, collector, RenderTypes.entityCutoutNoCull(texture), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
