import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Recursos gráficos compartilhados pela renderização do jogo. */
final class RenderAssets {
    static final Color CONTORNO = new Color(0x2a2118);
    static final Color[] TELHADOS = {
        new Color(0xb5482f), new Color(0x8a5a33), new Color(0x5d6f8c),
        new Color(0x3f8a7a), new Color(0xc98a2c)
    };
    static final Color[] PAREDES = {
        new Color(0xe3cfa4), new Color(0xd9a67a),
        new Color(0xcfd3c4), new Color(0xe8e0d0)
    };
    static final BufferedImage GRAMA = criarGrama();

    private RenderAssets() {}

    private static BufferedImage criarGrama() {
        BufferedImage img = new BufferedImage(48, 48, BufferedImage.TYPE_INT_RGB);
        int[] tons = {0x4f8f2f, 0x579a34, 0x4a872c, 0x61a53a};
        Random r = new Random(7);
        for (int x = 0; x < 48; x += 3) {
            for (int y = 0; y < 48; y += 3) {
                int cor = tons[r.nextInt(tons.length)];
                for (int a = 0; a < 3; a++)
                    for (int b = 0; b < 3; b++) img.setRGB(x + a, y + b, cor);
            }
        }
        return img;
    }

    static void face(Graphics2D g, Shape forma, Color cor) {
        g.setColor(cor);
        g.fill(forma);
        g.setStroke(new BasicStroke(2));
        g.setColor(CONTORNO);
        g.draw(forma);
    }

    static void janela(Graphics2D g, int x, int y, int largura, int altura) {
        g.setColor(new Color(0x8b6b45));
        g.fillRect(x, y, largura, altura);
        g.setColor(new Color(0xc9a878));
        g.fillRect(x, y, largura, 3);
        g.fillRect(x, y, 3, altura);
        g.setColor(new Color(0x4a3520));
        g.fillRect(x, y + altura - 3, largura, 3);
        g.fillRect(x + largura - 3, y, 3, altura);
    }
}
