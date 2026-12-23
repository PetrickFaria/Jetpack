package br.com.petrickfaria.jetpack.client;

import br.com.petrickfaria.jetpack.JetpackMod;
import br.com.petrickfaria.jetpack.item.JetpackItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import com.google.common.reflect.TypeToken;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = JetpackMod.MOD_ID, value = Dist.CLIENT)
public final class JetpackClientRender {
    @SubscribeEvent
    public static void registerLayer(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(JetpackBackModel.LAYER, JetpackBackModel::createLayer);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            AvatarRenderer<AbstractClientPlayer> renderer = event.getPlayerRenderer(skin);
            if (renderer != null) renderer.addLayer(new JetpackBackLayer(renderer, event.getEntityModels()));
        }
    }

    @SubscribeEvent
    public static void extractEquipment(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<EntityRenderer<Entity, EntityRenderState>>() {},
                (entity, renderState) -> {
                    if (!(entity instanceof AbstractClientPlayer player) || !(renderState instanceof AvatarRenderState state))
                        return;
                    var stack = JetpackClientState.getEquipment(player.getId());
                    state.setRenderData(JetpackBackLayer.TEXTURE, stack.getItem() instanceof JetpackItem
                            ? JetpackBackLayer.textureFor(BuiltInRegistries.ITEM.getKey(stack.getItem())) : null);
                });
    }

    @EventBusSubscriber(modid = JetpackMod.MOD_ID, value = Dist.CLIENT)
    public static final class ClientEvents {
        @SubscribeEvent public static void onEntityLeave(EntityLeaveLevelEvent event) {
            if (event.getLevel().isClientSide()) JetpackClientState.remove(event.getEntity().getId());
        }
    }
    private JetpackClientRender() {}
}
