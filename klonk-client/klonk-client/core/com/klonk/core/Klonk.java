package com.klonk.core;

import java.io.*;
import java.util.*;

/** Núcleo do client. Não importa nada do Minecraft, por isso serve para 1.8.9 e 1.21. */
public class Klonk {
    public interface Gfx {
        void rect(int x, int y, int w, int h, int argb);
        void text(String s, int x, int y, int argb);
        int width(String s);
    }
    public static class State {
        public int fps, ping;
        public double x, y, z;
        public boolean w, a, s, d, space, lmb, rmb;
        public final List<String> armor = new ArrayList<String>();
    }
    private static class Mod {
        final String id, nome; boolean on = true; int x, y, w = 60, h = 14;
        Mod(String id, String nome, int x, int y) { this.id = id; this.nome = nome; this.x = x; this.y = y; }
    }

    private static final int FUNDO = 0xF0171A21, CARD = 0xFF252A34, LARANJA = 0xFFFF8A1F,
            BRANCO = 0xFFF2F2F2, CINZA = 0xFF9AA2AE, VERDE = 0xFF2FA85C, VERMELHO = 0xFFC93A4E, HUD = 0x90000000;
    private static final String[] PERFIS = {"Padrão", "Arena PvP", "Bedwars"};

    private final File pasta;
    private final List<Mod> mods = new ArrayList<Mod>();
    private final List<Long> cliquesE = new ArrayList<Long>(), cliquesD = new ArrayList<Long>(),
            dados = new ArrayList<Long>(), levados = new ArrayList<Long>();
    private long cliqueEm, tapDe, wSolto, wApertado, ultimoDano, inicio, ultimaAcao, relatorioAte;
    private boolean pendente, avaliarTap, emLuta, antesW, antesE, antesD, editando;
    private int perfil, recorde, combo, maiorCombo, nDados, nLevados, nCliques, cliquesUteis, hurtAntes;
    private int px, py, sw, sh, dx, dy;
    private double distPendente, alcance;
    private String tap = "W-Tap: --";
    private int tapCor = CINZA;
    private String[] relatorio;
    private Mod arrastando;

    public Klonk(File pasta) {
        this.pasta = pasta;
        add("fps", "FPS", 4, 4); add("cps", "CPS", 4, 20); add("ping", "Ping", 4, 36);
        add("coord", "Coordenadas", 4, 52); add("keys", "Teclas", 4, 70); add("armor", "Armadura", 4, 135);
        add("combo", "Combo", 250, 140); add("reach", "Alcance", 250, 156); add("sprint", "Auto Sprint", 4, 185);
        // os três últimos são os recursos próprios do Klonk
        add("wtap", "Treino W-Tap", 250, 172); add("troca", "Placar Troca", 160, 4); add("report", "Relatório", 150, 35);
        Properties g = ler("klonk.properties");
        perfil = Math.max(0, Math.min(2, numero(g.getProperty("perfil"))));
        recorde = numero(g.getProperty("recorde"));
        carregar();
    }

    public boolean autoSprint() { return on("sprint"); }

    /** Chamar quando o jogador ataca uma entidade viva. */
    public void attack(int alvoHurt, double dist) {
        if (alvoHurt <= 1 && (!pendente || agora() - cliqueEm > 600)) {
            pendente = true; cliqueEm = agora(); distPendente = dist;
        }
    }

    /** Chamar uma vez por tick. O acerto só conta quando o alvo realmente toma dano. */
    public void tick(int alvoHurt, int meuHurt) {
        long t = agora();
        if (pendente && alvoHurt >= 9 && t - cliqueEm < 600) {
            pendente = false;
            if (!emLuta) {
                emLuta = true; inicio = cliqueEm; nDados = 0; nCliques = 1; maiorCombo = 0; combo = 0;
                nLevados = t - ultimoDano < 1500 ? 1 : 0;
            }
            nDados++; combo++;
            maiorCombo = Math.max(maiorCombo, combo); recorde = Math.max(recorde, combo);
            alcance = distPendente; ultimaAcao = t; cliquesUteis = nCliques;
            dados.add(t); avaliarTap = true; tapDe = cliqueEm;
        }
        if (meuHurt > hurtAntes) {
            ultimoDano = t; combo = 0;
            if (emLuta) { nLevados++; ultimaAcao = t; cliquesUteis = nCliques; levados.add(t); }
        }
        hurtAntes = meuHurt;
        if (emLuta && t - ultimaAcao > 5000) {
            emLuta = false; combo = 0;
            double seg = Math.max(1, (ultimaAcao - inicio) / 1000.0);
            relatorio = new String[] {"Relatório da luta",
                    String.format("Duração: %.1f s", seg),
                    "Acertos: " + nDados + "  Levados: " + nLevados,
                    "Aproveitamento: " + 100 * nDados / (nDados + nLevados) + "%",
                    "Maior combo: " + maiorCombo + " (recorde " + recorde + ")",
                    String.format("CPS médio: %.1f", cliquesUteis / seg)};
            relatorioAte = t + 7000;
            salvar();
        }
    }

    private void frame(State s) {
        long t = agora();
        if (s.lmb && !antesE) { cliquesE.add(t); if (emLuta) nCliques++; }
        if (s.rmb && !antesD) cliquesD.add(t);
        if (s.w != antesW) { if (s.w) wApertado = t; else wSolto = t; }
        antesE = s.lmb; antesD = s.rmb; antesW = s.w;
        limpar(cliquesE, t, 1000); limpar(cliquesD, t, 1000);
        limpar(dados, t, 8000); limpar(levados, t, 8000);
        if (avaliarTap && t - tapDe > 500) {
            avaliarTap = false;
            if (wSolto >= tapDe - 50 && wApertado > wSolto) {
                long ms = Math.max(0, wApertado - tapDe);
                tap = "W-Tap: " + ms + " ms"; tapCor = ms <= 250 ? VERDE : LARANJA;
            } else { tap = "W-Tap: sem reset"; tapCor = VERMELHO; }
        }
    }

    public void hud(Gfx g, State s) { frame(s); desenharHud(g, s, false); }

    private void desenharHud(Gfx g, State s, boolean edit) {
        for (Mod m : mods) {
            if (!m.on) continue;
            switch (m.id) {
                case "fps": caixa(g, m, BRANCO, s.fps + " FPS"); break;
                case "cps": caixa(g, m, BRANCO, cliquesE.size() + " | " + cliquesD.size() + " CPS"); break;
                case "ping": caixa(g, m, BRANCO, s.ping + " ms"); break;
                case "coord": caixa(g, m, BRANCO, String.format("X %.0f  Y %.0f  Z %.0f", s.x, s.y, s.z)); break;
                case "keys": teclas(g, m, s); break;
                case "armor":
                    if (!s.armor.isEmpty()) caixa(g, m, BRANCO, s.armor.toArray(new String[0]));
                    else if (edit) caixa(g, m, CINZA, "Armadura");
                    break;
                case "combo": caixa(g, m, LARANJA, "Combo " + combo); break;
                case "reach": caixa(g, m, BRANCO, String.format("Alcance %.2f", alcance)); break;
                case "sprint": caixa(g, m, VERDE, "Auto Sprint"); break;
                case "wtap": caixa(g, m, tapCor, tap); break;
                case "troca": placar(g, m, edit); break;
                case "report":
                    if (relatorio != null && agora() < relatorioAte) caixa(g, m, BRANCO, relatorio);
                    else if (edit) caixa(g, m, CINZA, "Relatório de luta");
                    break;
                default: break;
            }
        }
    }

    private void caixa(Gfx g, Mod m, int cor, String... linhas) {
        int w = 0;
        for (String l : linhas) w = Math.max(w, g.width(l));
        m.w = w + 10; m.h = linhas.length * 10 + 4;
        g.rect(m.x, m.y, m.w, m.h, HUD);
        g.rect(m.x, m.y, 2, m.h, LARANJA);
        for (int i = 0; i < linhas.length; i++) g.text(linhas[i], m.x + 6, m.y + 3 + i * 10, cor);
    }

    private void botao(Gfx g, String s, int x, int y, int w, int cor) {
        g.rect(x, y, w, 15, cor);
        g.text(s, x + (w - g.width(s)) / 2, y + 4, BRANCO);
    }

    private void teclas(Gfx g, Mod m, State s) {
        m.w = 62; m.h = 59;
        botao(g, "W", m.x + 21, m.y, 20, s.w ? LARANJA : HUD);
        botao(g, "A", m.x, m.y + 17, 20, s.a ? LARANJA : HUD);
        botao(g, "S", m.x + 21, m.y + 17, 20, s.s ? LARANJA : HUD);
        botao(g, "D", m.x + 42, m.y + 17, 20, s.d ? LARANJA : HUD);
        botao(g, "LMB", m.x, m.y + 34, 30, s.lmb ? LARANJA : HUD);
        botao(g, "RMB", m.x + 32, m.y + 34, 30, s.rmb ? LARANJA : HUD);
        g.rect(m.x, m.y + 51, 62, 8, s.space ? LARANJA : HUD);
    }

    private void placar(Gfx g, Mod m, boolean edit) {
        int d = dados.size(), l = levados.size();
        if (d + l == 0 && !edit) return;
        m.w = 100; m.h = 20;
        g.rect(m.x, m.y, 100, 20, HUD);
        String t = "Troca " + d + " x " + l;
        g.text(t, m.x + (100 - g.width(t)) / 2, m.y + 4, BRANCO);
        int v = d + l == 0 ? 50 : 100 * d / (d + l);
        g.rect(m.x, m.y + 16, v, 4, VERDE);
        g.rect(m.x + v, m.y + 16, 100 - v, 4, VERMELHO);
    }

    public void menu(Gfx g, int largura, int altura, State s) {
        sw = largura; sh = altura; px = (sw - 364) / 2; py = (sh - 200) / 2;
        g.rect(0, 0, sw, sh, 0x88000000);
        if (editando) {
            desenharHud(g, s, true);
            botao(g, "Concluir", sw / 2 - 40, sh / 2 - 8, 80, LARANJA);
            return;
        }
        g.rect(px, py, 364, 200, FUNDO);
        g.rect(px, py, 364, 3, LARANJA);
        g.text("Klonk Client", px + 8, py + 11, LARANJA);
        g.text("* exclusivo do Klonk", px + 100, py + 11, CINZA);
        for (int i = 0; i < PERFIS.length; i++)
            botao(g, PERFIS[i], px + 8, py + 28 + i * 20, 84, i == perfil ? LARANJA : CARD);
        botao(g, "Editar HUD", px + 8, py + 174, 84, CARD);
        for (int i = 0; i < mods.size(); i++) {
            Mod m = mods.get(i);
            int cx = px + 100 + (i % 3) * 87, cy = py + 28 + (i / 3) * 42;
            g.rect(cx, cy, 83, 38, CARD);
            g.text((i >= 9 ? "*" : "") + m.nome, cx + 4, cy + 6, i >= 9 ? LARANJA : BRANCO);
            botao(g, m.on ? "Ativo" : "Desligado", cx + 3, cy + 20, 77, m.on ? VERDE : VERMELHO);
        }
    }

    public void click(int mx, int my) {
        if (editando) {
            if (dentro(mx, my, sw / 2 - 40, sh / 2 - 8, 80, 15)) { editando = false; return; }
            for (Mod m : mods)
                if (m.on && dentro(mx, my, m.x, m.y, m.w, m.h)) { arrastando = m; dx = mx - m.x; dy = my - m.y; }
            return;
        }
        for (int i = 0; i < PERFIS.length; i++)
            if (dentro(mx, my, px + 8, py + 28 + i * 20, 84, 15)) { salvar(); perfil = i; carregar(); salvar(); return; }
        if (dentro(mx, my, px + 8, py + 174, 84, 15)) { editando = true; return; }
        for (int i = 0; i < mods.size(); i++)
            if (dentro(mx, my, px + 100 + (i % 3) * 87, py + 28 + (i / 3) * 42, 83, 38)) {
                mods.get(i).on = !mods.get(i).on; salvar(); return;
            }
    }

    public void drag(int mx, int my) {
        if (arrastando == null) return;
        arrastando.x = Math.max(0, Math.min(sw - arrastando.w, mx - dx));
        arrastando.y = Math.max(0, Math.min(sh - arrastando.h, my - dy));
    }
    public void release() { if (arrastando != null) { arrastando = null; salvar(); } }
    public void fechar() { release(); editando = false; }

    private void add(String id, String nome, int x, int y) { mods.add(new Mod(id, nome, x, y)); }
    private boolean on(String id) { for (Mod m : mods) if (m.id.equals(id)) return m.on; return false; }
    private static long agora() { return System.nanoTime() / 1000000L + 100000L; }
    private static boolean dentro(int mx, int my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    private static void limpar(List<Long> l, long t, long max) { while (!l.isEmpty() && t - l.get(0) > max) l.remove(0); }
    private static int numero(String s) { try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; } }

    private Properties ler(String nome) {
        Properties p = new Properties();
        File f = new File(pasta, nome);
        if (!f.exists()) return p;
        try (InputStream in = new FileInputStream(f)) { p.load(in); }
        catch (IOException e) { System.err.println("Klonk: " + e); }
        return p;
    }
    private void gravar(String nome, Properties p) {
        pasta.mkdirs();
        try (OutputStream out = new FileOutputStream(new File(pasta, nome))) { p.store(out, "Klonk Client"); }
        catch (IOException e) { System.err.println("Klonk: " + e); }
    }
    private void carregar() {
        Properties p = ler("klonk-perfil" + perfil + ".properties");
        for (Mod m : mods) {
            String v = p.getProperty(m.id);
            if (v == null) continue;
            String[] q = v.split(",");
            if (q.length == 3) { m.on = Boolean.parseBoolean(q[0]); m.x = numero(q[1]); m.y = numero(q[2]); }
        }
    }
    private void salvar() {
        Properties p = new Properties(), g = new Properties();
        for (Mod m : mods) p.setProperty(m.id, m.on + "," + m.x + "," + m.y);
        g.setProperty("perfil", String.valueOf(perfil));
        g.setProperty("recorde", String.valueOf(recorde));
        gravar("klonk-perfil" + perfil + ".properties", p);
        gravar("klonk.properties", g);
    }
}
