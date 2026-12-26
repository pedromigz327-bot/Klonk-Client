package com.klonk.fabric;

import com.klonk.core.Klonk;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import org.lwjgl.glfw.GLFW;

public class KlonkFabric implements ClientModInitializer {
    private MinecraftClient mc;
    private Klonk k;
    private LivingEntity alvo;
    private boolean sprintAntes;

    @Override
    public void onInitializeClient() {
        mc = MinecraftClient.getInstance();
        k = new Klonk(FabricLoader.getInstance().getConfigDir().toFile());
        KeyBinding abrir = KeyBindingHelper.registerKeyBinding(
                new KeyBinding("Abrir Klonk", GLFW.GLFW_KEY_RIGHT_SHIFT, "Klonk Client"));

        HudRenderCallback.EVENT.register((ctx, counter) -> {
            if (mc.player != null && !mc.options.hudHidden && !(mc.currentScreen instanceof Menu))
                k.hud(gfx(ctx), estado());
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && entity instanceof LivingEntity && mc.crosshairTarget != null) {
                alvo = (LivingEntity) entity;
                k.attack(alvo.hurtTime, player.getEyePos().distanceTo(mc.crosshairTarget.getPos()));
            }
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            while (abrir.wasPressed()) c.setScreen(new Menu());
            if (c.player == null) return;
            k.tick(alvo == null ? 0 : alvo.hurtTime, c.player.hurtTime);
            boolean sprint = k.autoSprint();
            if (sprint) c.options.sprintKey.setPressed(true);
            else if (sprintAntes) c.options.sprintKey.setPressed(false);
            sprintAntes = sprint;
        });
    }

    private Klonk.State estado() {
        Klonk.State s = new Klonk.State();
        s.fps = mc.getCurrentFps();
        PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        s.ping = e == null ? 0 : e.getLatency();
        s.x = mc.player.getX(); s.y = mc.player.getY(); s.z = mc.player.getZ();
        s.w = mc.options.forwardKey.isPressed(); s.a = mc.options.leftKey.isPressed();
        s.s = mc.options.backKey.isPressed(); s.d = mc.options.rightKey.isPressed();
        s.space = mc.options.jumpKey.isPressed();
        s.lmb = mc.options.attackKey.isPressed(); s.rmb = mc.options.useKey.isPressed();
        for (ItemStack i : mc.player.getArmorItems()) {
            if (i.isEmpty()) continue;
            String dur = i.isDamageable() ? " " + (100 - i.getDamage() * 100 / i.getMaxDamage()) + "%" : "";
            s.armor.add(0, i.getName().getString() + dur);
        }
        return s;
    }

    private Klonk.Gfx gfx(DrawContext ctx) {
        return new Klonk.Gfx() {
            public void rect(int x, int y, int w, int h, int c) { ctx.fill(x, y, x + w, y + h, c); }
            public void text(String t, int x, int y, int c) { ctx.drawTextWithShadow(mc.textRenderer, t, x, y, c); }
            public int width(String t) { return mc.textRenderer.getWidth(t); }
        };
    }

    private class Menu extends Screen {
        Menu() { super(Text.literal("Klonk Client")); }
        @Override public void render(DrawContext ctx, int mx, int my, float delta) { k.menu(gfx(ctx), width, height, estado()); }
        @Override public boolean mouseClicked(double x, double y, int b) { if (b == 0) k.click((int) x, (int) y); return true; }
        @Override public boolean mouseDragged(double x, double y, int b, double dx, double dy) { k.drag((int) x, (int) y); return true; }
        @Override public boolean mouseReleased(double x, double y, int b) { k.release(); return true; }
        @Override public void removed() { k.fechar(); }
        @Override public boolean shouldPause() { return false; }
    }
}
