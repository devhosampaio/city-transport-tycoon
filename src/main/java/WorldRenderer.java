import java.awt.*;
import java.awt.geom.*;
import java.util.*;

/**
 * Utilitários de desenho do mundo isométrico.
 * Mantém projeção e construção das formas junto às operações gráficas.
 */
public final class WorldRenderer {
    private WorldRenderer() {}

    static Point2D tela(LinhaPropria jogo, LinhaPropria.Pt p, double h) {
        return jogo.camera.mundoParaTela(p.x(), p.y(), h, jogo.s.camX, jogo.s.camY,
                jogo.getWidth(), jogo.getHeight());
    }

    static Path2D forma(LinhaPropria jogo, double h, LinhaPropria.Pt... pts) {
        Path2D f = new Path2D.Double();
        for (int i = 0; i < pts.length; i++) {
            Point2D q = tela(jogo, pts[i], h);
            if (i == 0) f.moveTo(q.getX(), q.getY()); else f.lineTo(q.getX(), q.getY());
        }
        return f;
    }

    static Path2D quadrado(LinhaPropria jogo, LinhaPropria.Bloco b) {
        Path2D f = forma(jogo, 0,
                new LinhaPropria.Pt(b.i() * LinhaPropria.T, b.j() * LinhaPropria.T),
                new LinhaPropria.Pt((b.i() + 1) * LinhaPropria.T, b.j() * LinhaPropria.T),
                new LinhaPropria.Pt((b.i() + 1) * LinhaPropria.T, (b.j() + 1) * LinhaPropria.T),
                new LinhaPropria.Pt(b.i() * LinhaPropria.T, (b.j() + 1) * LinhaPropria.T));
        f.closePath();
        return f;
    }

    static void solido(LinhaPropria jogo, Graphics2D g, LinhaPropria.Pt[] base,
            double de, double ate, Color parede, Color topo, boolean janelas) {
        Integer[] ordem = new Integer[base.length];
        for (int i = 0; i < ordem.length; i++) ordem[i] = i;
        Arrays.sort(ordem, Comparator.comparingDouble(i ->
                -(base[i].x() + base[i].y() + base[(i + 1) % base.length].x()
                        + base[(i + 1) % base.length].y())));
        for (int i : ordem) {
            LinhaPropria.Pt a = base[i], b = base[(i + 1) % base.length];
            Path2D f = forma(jogo, de, a, b);
            Point2D p1 = tela(jogo, b, ate), p2 = tela(jogo, a, ate);
            f.lineTo(p1.getX(), p1.getY()); f.lineTo(p2.getX(), p2.getY()); f.closePath();
            boolean sombra = Math.abs(a.x() - b.x()) < Math.abs(a.y() - b.y());
            RenderAssets.face(g, f, sombra ? parede.darker() : parede);
            if (!janelas || jogo.camera.getZoom() < 0.5) continue;
            int n = (int) (a.dist(b) / 9);
            g.setColor(new Color(sombra ? 0x2c4a63 : 0x5d93b8));
            for (double h = de + 3; h + 3 <= ate; h += 6)
                for (int k = 1; k < n; k++) {
                    Point2D q = tela(jogo,
                            new LinhaPropria.Pt(a.x() + (b.x() - a.x()) * k / n,
                                    a.y() + (b.y() - a.y()) * k / n), h + 1.5);
                    g.fillRect((int) q.getX() - 1, (int) q.getY() - 2, 4, 5);
                }
        }
        RenderAssets.face(g, forma(jogo, ate, base), topo);
    }
}
