package ru.yori.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.LivingEntity;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import org.lwjgl.glfw.GLFW;
import ru.yori.client.gui.ClickGui;
import ru.yori.client.module.Module;
import ru.yori.client.module.ModuleManager;
import ru.yori.client.module.Modules;

public class ClientHandler {
    public static final KeyBinding OPEN = new KeyBinding("Меню YoriClient", GLFW.GLFW_KEY_RIGHT_SHIFT, "YoriClient");

    public static void init() {
        ClientRegistry.registerKeyBinding(OPEN);
        ModuleManager.init();
        Config.load();
        MinecraftForge.EVENT_BUS.register(new ClientHandler());
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        double dx = mc.player.getX() - mc.player.xo, dz = mc.player.getZ() - mc.player.zo;
        State.speed = Math.sqrt(dx * dx + dz * dz) * 20.0;

        while (OPEN.consumeClick()) {
            if (mc.screen == null) mc.setScreen(new ClickGui());
        }
        for (Module m : ModuleManager.modules) {
            if (m.enabled) m.onTick();
        }
    }

    @SubscribeEvent
    public void onFov(EntityViewRenderEvent.FOVModifier e) {
        Modules.Zoom z = ModuleManager.get(Modules.Zoom.class);
        if (z != null && z.enabled && z.isHeld()) e.setFOV(e.getFOV() / z.factor.value);
    }

    @SubscribeEvent
    public void onOverlayPre(RenderGameOverlayEvent.Pre e) {
        Modules.NoRender nr = ModuleManager.get(Modules.NoRender.class);
        if (nr != null && nr.enabled) {
            if ((e.getType() == RenderGameOverlayEvent.ElementType.HELMET && nr.pumpkin.value)
                    || (e.getType() == RenderGameOverlayEvent.ElementType.PORTAL && nr.hurt.value)) {
                e.setCanceled(true);
                return;
            }
        }
        if (e.getType() != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
        Modules.Crosshair c = ModuleManager.get(Modules.Crosshair.class);
        if (c != null && c.enabled) {
            e.setCanceled(true);
            Hud.crosshair(e.getMatrixStack(), c);
        }
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Hud.render(e.getMatrixStack());
    }

    @SubscribeEvent
    public void onWorld(RenderWorldLastEvent e) {
        WorldRender.render(e.getMatrixStack(), e.getPartialTicks());
    }

    @SubscribeEvent
    public void onNameplate(net.minecraftforge.client.event.RenderNameplateEvent e) {
        Modules.NameTags tags = ModuleManager.get(Modules.NameTags.class);
        if (tags == null || !tags.enabled || !(e.getEntity() instanceof LivingEntity)) return;
        LivingEntity entity = (LivingEntity) e.getEntity();
        if (entity == Minecraft.getInstance().player) return;
        boolean player = entity instanceof net.minecraft.entity.player.PlayerEntity;
        if (player ? !tags.players.value : !tags.mobs.value) return;
        StringBuilder label = new StringBuilder(e.getContent().getString());
        if (tags.health.value) label.append("  §c").append(String.format(java.util.Locale.ROOT, "%.1f", entity.getHealth())).append("❤");
        if (tags.distance.value && Minecraft.getInstance().player != null)
            label.append("  §7").append((int) Minecraft.getInstance().player.distanceTo(entity)).append("m");
        e.setContent(new net.minecraft.util.text.StringTextComponent(label.toString()));
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getPlayer() != mc.player) return;
        if (e.getTarget() instanceof LivingEntity) {
            State.setTarget((LivingEntity) e.getTarget());
            Modules.TargetESP te = ModuleManager.get(Modules.TargetESP.class);
            if (te != null && te.enabled && te.sound.value) te.playSound();
        }
    }

    @SubscribeEvent
    public void onKnockback(LivingKnockBackEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getEntityLiving() != mc.player) return;
        Modules.AntiKnockback module = ModuleManager.get(Modules.AntiKnockback.class);
        if (module == null || !module.enabled) return;
        float vertical = (float) (module.vertical.value / 100.0);
        double horizontal = module.horizontal.value / 100.0;
        e.setStrength(e.getStrength() * vertical);
        e.setRatioX(e.getRatioX() * horizontal);
        e.setRatioZ(e.getRatioZ() * horizontal);
    }

    @SubscribeEvent
    public void onInputUpdate(InputUpdateEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getPlayer() != mc.player || mc.player == null || !mc.player.isUsingItem()) return;
        Modules.NoSlow module = ModuleManager.get(Modules.NoSlow.class);
        if (module == null || !module.enabled) return;
        boolean eating = mc.player.getUseItem().isEdible();
        boolean blocking = mc.player.isBlocking();
        if ((eating && !module.whileEating.value) || (blocking && !module.whileBlocking.value)) return;
        if (!eating && !blocking) return;
        net.minecraft.util.MovementInput input = e.getMovementInput();
        if (input == null) return;
        input.forwardImpulse *= 5.0F;
        input.leftImpulse *= 5.0F;
        float length = (float) Math.sqrt(input.forwardImpulse * input.forwardImpulse + input.leftImpulse * input.leftImpulse);
        if (length > 1.0F) {
            input.forwardImpulse /= length;
            input.leftImpulse /= length;
        }
    }

    @SubscribeEvent
    public void onBlockOverlay(net.minecraftforge.client.event.RenderBlockOverlayEvent e) {
        Modules.NoRender nr = ModuleManager.get(Modules.NoRender.class);
        if (nr == null || !nr.enabled) return;
        if (e.getOverlayType() == net.minecraftforge.client.event.RenderBlockOverlayEvent.OverlayType.FIRE && nr.fire.value) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent e) {
        if (e.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        for (Module m : ModuleManager.modules) {
            if (m instanceof Modules.Zoom) continue;
            if (m.bindSetting() != null && m.bindSetting().keyCode != 0 && m.bindSetting().keyCode == e.getKey()) m.toggle();
        }
    }

    @SubscribeEvent
    public void onMouse(InputEvent.MouseInputEvent e) {
        if (e.getAction() == GLFW.GLFW_PRESS) State.click(e.getButton());
    }
}
