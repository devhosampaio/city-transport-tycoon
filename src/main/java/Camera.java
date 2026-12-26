import java.awt.Point;
import java.awt.geom.Point2D;

/**
 * Responsável pela conversão entre coordenadas do mundo e da tela,
 * movimentação e zoom da câmera isométrica.
 * Não é serializada: a posição persistida continua em Estado.camX/camY.
 */
public final class Camera {
    private static final double FATOR_ISOMETRICO = 0.707;
    private double zoom = 1.6;

    public double getZoom() {
        return zoom;
    }

    public void ajustarZoom(double rotacaoRoda) {
        zoom = Math.max(0.12, Math.min(3.5,
                zoom * Math.pow(0.88, rotacaoRoda)));
    }

    public Point2D mundoParaTela(double x, double y, double altura,
                                 double centroX, double centroY,
                                 int largura, int alturaTela) {
        double dx = x - centroX;
        double dy = y - centroY;
        double k = zoom * FATOR_ISOMETRICO;
        return new Point2D.Double(
                largura / 2.0 + (dx - dy) * k,
                alturaTela / 2.0 - (dx + dy) * k * 0.5 - altura * zoom * 0.8
        );
    }

    /** Retorna {x, y} no mundo para um ponto da tela. */
    public double[] telaParaMundo(Point ponto, double centroX, double centroY,
                                  int largura, int alturaTela) {
        double k = zoom * FATOR_ISOMETRICO;
        double u = (ponto.x - largura / 2.0) / k;
        double v = (alturaTela / 2.0 - ponto.y) / (k * 0.5);
        return new double[]{
                centroX + (u + v) / 2.0,
                centroY + (v - u) / 2.0
        };
    }

    /** Calcula o deslocamento da câmera para manter o arrasto isométrico original. */
    public double[] calcularArrasto(Point origem, Point destino,
                                    double centroX, double centroY,
                                    int largura, int alturaTela) {
        double[] de = telaParaMundo(origem, centroX, centroY, largura, alturaTela);
        double[] para = telaParaMundo(destino, centroX, centroY, largura, alturaTela);
        return new double[]{de[0] - para[0], de[1] - para[1]};
    }
}
