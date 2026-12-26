package com.klonk.forge;

import com.klonk.core.Klonk;
import java.io.File;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = "klonk", name = "Klonk Client", version = "1.0.0", clientSideOnly = true)
public class KlonkForge {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final KeyBinding abrir = new KeyBinding("Abrir Klonk", Keyboard.KEY_RSHIFT, "Klonk Client");
    private Klonk k;
    private EntityLivingBase alvo;
    private boolean sprintAntes;

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        k = new Klonk(new File(mc.mcDataDir, "config"));
        ClientRegistry.registerKeyBinding(abrir);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void hud(RenderGameOverlayEvent.Post e) {
        if (e.type == RenderGameOverlayEvent.ElementType.ALL && mc.thePlayer != null && !(mc.currentScreen instanceof Menu))
            k.hud(gfx(), estado());
    }

    @SubscribeEvent
    public void ataque(AttackEntityEvent e) {
        if (e.entityPlayer != mc.thePlayer || !(e.target instanceof EntityLivingBase) || mc.objectMouseOver == null) return;
        alvo = (EntityLivingBase) e.target;
        k.attack(alvo.hurtTime, mc.thePlayer.getPositionEyes(1f).distanceTo(mc.objectMouseOver.hitVec));
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (mc.thePlayer == null) return;
        if (abrir.isPressed()) mc.displayGuiScreen(new Menu());
        k.tick(alvo == null ? 0 : alvo.hurtTime, mc.thePlayer.hurtTime);
        boolean sprint = k.autoSprint();
        int tecla = mc.gameSettings.keyBindSprint.getKeyCode();
        if (sprint) KeyBinding.setKeyBindState(tecla, true);
        else if (sprintAntes) KeyBinding.setKeyBindState(tecla, false);
        sprintAntes = sprint;
    }

    private Klonk.State estado() {
        Klonk.State s = new Klonk.State();
        s.fps = Minecraft.getDebugFPS();
        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
        s.ping = info == null ? 0 : info.getResponseTime();
        s.x = mc.thePlayer.posX; s.y = mc.thePlayer.posY; s.z = mc.thePlayer.posZ;
        s.w = mc.gameSettings.keyBindForward.isKeyDown(); s.a = mc.gameSettings.keyBindLeft.isKeyDown();
        s.s = mc.gameSettings.keyBindBack.isKeyDown(); s.d = mc.gameSettings.keyBindRight.isKeyDown();
        s.space = mc.gameSettings.keyBindJump.isKeyDown();
        s.lmb = mc.gameSettings.keyBindAttack.isKeyDown(); s.rmb = mc.gameSettings.keyBindUseItem.isKeyDown();
        for (ItemStack i : mc.thePlayer.inventory.armorInventory) {
            if (i == null) continue;
            String dur = i.isItemStackDamageable() ? " " + (100 - i.getItemDamage() * 100 / i.getMaxDamage()) + "%" : "";
            s.armor.add(0, i.getDisplayName() + dur);
        }
        return s;
    }

    private Klonk.Gfx gfx() {
        return new Klonk.Gfx() {
            public void rect(int x, int y, int w, int h, int c) { Gui.drawRect(x, y, x + w, y + h, c); }
            public void text(String t, int x, int y, int c) { mc.fontRendererObj.drawStringWithShadow(t, x, y, c); }
            public int width(String t) { return mc.fontRendererObj.getStringWidth(t); }
        };
    }

    private class Menu extends GuiScreen {
        @Override public void drawScreen(int mx, int my, float p) { k.menu(gfx(), width, height, estado()); }
        @Override protected void mouseClicked(int x, int y, int b) throws IOException { if (b == 0) k.click(x, y); }
        @Override protected void mouseClickMove(int x, int y, int b, long t) { k.drag(x, y); }
        @Override protected void mouseReleased(int x, int y, int state) { k.release(); }
        @Override public void onGuiClosed() { k.fechar(); }
        @Override public boolean doesGuiPauseGame() { return false; }
    }
}
