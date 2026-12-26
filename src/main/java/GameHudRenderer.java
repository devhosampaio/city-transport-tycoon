import java.awt.*;
import java.awt.geom.*;
import java.util.Locale;

/** Desenha as informações e os avisos sobrepostos ao mundo do jogo. */
public final class GameHudRenderer {
    private GameHudRenderer() {}

    public static void desenhar(Graphics2D g, LinhaPropria jogo) {
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
                for (Parada p : s.paradas) {
                    Point2D q = WorldRenderer.tela(this, p.p, 0);
                    g.setColor(RenderAssets.CONTORNO);
                    g.drawString(String.valueOf((int) p.fila), (int) q.getX() - (p.fila >= 10 ? 8 : 4), (int) q.getY() - 24);
                }
                if (mouse != null && vizinho(bloco(mundo(mouse))) && !s.blocos.contains(bloco(mundo(mouse)))) {
                    int x = mouse.x - 50, y = mouse.y - 66;
                    RenderAssets.janela(g, x, y, 100, 52);
                    g.setColor(Color.WHITE); g.setStroke(new BasicStroke(3));
                    g.drawArc(x + 44, y + 7, 12, 14, 0, 180); g.fillRect(x + 41, y + 14, 18, 13);
                    g.drawString("R$ " + (int) preco(), x + 25, y + 43);
                    if (!baixados.containsKey(bloco(mundo(mouse)))) { RenderAssets.janela(g, x - 10, y + 54, 120, 22); g.setColor(Color.WHITE); g.drawString("carregando…", x + 6, y + 70); }
                }
                String topo = String.format("Caixa R$ %,.0f   Passageiros %d   Blocos %d   %dx", s.dinheiro, s.entregues, s.blocos.size(), velocidade);
                String[] textos = {topo, aviso};
                for (int i = 0; i < 2; i++) {
                    int larg = g.getFontMetrics().stringWidth(textos[i]) + 28, x = (getWidth() - larg) / 2, y = 10 + i * 36;
                    RenderAssets.janela(g, x, y, larg, 30);
                    g.setColor(i == 0 ? new Color(0xffe680) : Color.WHITE);
                    g.drawString(textos[i], x + 14, y + 20);
                }
    }
}
