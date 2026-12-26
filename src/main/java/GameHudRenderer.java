import java.awt.*;
import java.awt.geom.*;

/** Desenha as informações e os avisos sobrepostos ao mundo do jogo. */
public final class GameHudRenderer {
    private GameHudRenderer() {}

    public static void desenhar(Graphics2D g, LinhaPropria jogo) {
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
        for (LinhaPropria.Parada parada : jogo.s.paradas) {
            Point2D ponto = WorldRenderer.tela(jogo, parada.p, 0);
            g.setColor(RenderAssets.CONTORNO);
            g.drawString(String.valueOf((int) parada.fila),
                    (int) ponto.getX() - (parada.fila >= 10 ? 8 : 4),
                    (int) ponto.getY() - 24);
        }

        if (jogo.mouse != null) {
            LinhaPropria.Bloco sobMouse = LinhaPropria.bloco(jogo.mundo(jogo.mouse));
            if (jogo.vizinho(sobMouse) && !jogo.s.blocos.contains(sobMouse)) {
                int x = jogo.mouse.x - 50, y = jogo.mouse.y - 66;
                RenderAssets.janela(g, x, y, 100, 52);
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(3));
                g.drawArc(x + 44, y + 7, 12, 14, 0, 180);
                g.fillRect(x + 41, y + 14, 18, 13);
                g.drawString("R$ " + (int) jogo.preco(), x + 25, y + 43);
                if (!jogo.baixados.containsKey(sobMouse)) {
                    RenderAssets.janela(g, x - 10, y + 54, 120, 22);
                    g.setColor(Color.WHITE);
                    g.drawString("carregando…", x + 6, y + 70);
                }
            }
        }

        String topo = String.format("Caixa R$ %,.0f   Passageiros %d   Blocos %d   %dx",
                jogo.s.dinheiro, jogo.s.entregues, jogo.s.blocos.size(), jogo.velocidade);
        String[] textos = {topo, jogo.aviso};
        for (int i = 0; i < textos.length; i++) {
            int largura = g.getFontMetrics().stringWidth(textos[i]) + 28;
            int x = (jogo.getWidth() - largura) / 2;
            int y = 10 + i * 36;
            RenderAssets.janela(g, x, y, largura, 30);
            g.setColor(i == 0 ? new Color(0xffe680) : Color.WHITE);
            g.drawString(textos[i], x + 14, y + 20);
        }
    }
}
