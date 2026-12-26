import java.awt.*;
import java.awt.event.*;

/** Registra e encaminha os eventos de mouse para o estado do jogo. */
public final class GameInputController {
    private GameInputController() {}

    public static void registrar(LinhaPropria jogo) {
        MouseAdapter m = new MouseAdapter() {
            private boolean arrastou;

            public void mousePressed(MouseEvent e) {
                jogo.arrasto = e.getPoint();
                jogo.mouse = e.getPoint();
                arrastou = false;
            }
            public void mouseMoved(MouseEvent e) {
                jogo.mouse = e.getPoint();
            }
            public void mouseExited(MouseEvent e) {
                jogo.mouse = null;
            }
            public void mouseDragged(MouseEvent e) {
                if (jogo.arrasto == null || jogo.arrasto.distance(e.getPoint()) < 5) return;
                arrastou = true;
                double[] deslocamento = jogo.camera.calcularArrasto(
                        jogo.arrasto, e.getPoint(), jogo.s.camX, jogo.s.camY,
                        jogo.getWidth(), jogo.getHeight());
                jogo.s.camX += deslocamento[0];
                jogo.s.camY += deslocamento[1];
                jogo.arrasto = e.getPoint();
                jogo.mouse = null;
            }
            public void mouseReleased(MouseEvent e) {
                // O clique não pode depender de mouseMoved: esse evento pode não
                // ter ocorrido antes do pressionamento do botão.
                if (!arrastou) {
                    jogo.clicar(e.getPoint(), e.getButton() == MouseEvent.BUTTON3);
                }
                jogo.mouse = e.getPoint();
                jogo.arrasto = null;
                arrastou = false;
            }
            public void mouseWheelMoved(MouseWheelEvent e) {
                jogo.camera.ajustarZoom(e.getPreciseWheelRotation());
                jogo.repaint();
            }
        };
        jogo.addMouseListener(m);
        jogo.addMouseMotionListener(m);
        jogo.addMouseWheelListener(m);
    }
}
