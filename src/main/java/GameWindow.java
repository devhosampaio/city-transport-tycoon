import java.awt.BorderLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Responsável pela janela Swing e pelos temporizadores principais.
 * A simulação e o estado continuam em LinhaPropria nesta primeira etapa.
 */
public final class GameWindow {
    private GameWindow() {}

    public static void iniciar() {
        SwingUtilities.invokeLater(() -> {
            LinhaPropria jogo = new LinhaPropria();
            jogo.abrir();

            JFrame janela = new JFrame("Linha Própria");
            janela.add(jogo);
            janela.add(GameToolbar.criar(jogo), BorderLayout.SOUTH);
            janela.pack();
            janela.setLocationRelativeTo(null);
            janela.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            janela.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    jogo.salvar();
                }
            });
            janela.setVisible(true);

            // Busca dados de mapa periodicamente, sem bloquear a interface.
            new Timer(2500, e -> jogo.buscarPrevia()).start();

            // Atualiza a simulação e redesenha o mundo.
            long[] antes = {System.nanoTime()};
            new Timer(30, e -> {
                long agora = System.nanoTime();
                jogo.passo(Math.min((agora - antes[0]) / 1e9, 0.1) * jogo.velocidade);
                antes[0] = agora;
                jogo.repaint();
            }).start();
        });
    }
}
