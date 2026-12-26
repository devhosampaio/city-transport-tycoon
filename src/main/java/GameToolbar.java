import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;

/** Monta a barra de ferramentas e conecta os comandos à partida. */
public final class GameToolbar {
    private GameToolbar() {}

    static JPanel criar(LinhaPropria jogo) {
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        barra.setBackground(new Color(0x6e5334));

        botao(jogo, barra, "⚑ Parada", () -> {
            jogo.criandoParada = !jogo.criandoParada;
            jogo.aviso = jogo.criandoParada
                    ? "Clique perto de uma rua. Botão direito remove."
                    : "Modo parada desligado.";
        });
        botao(jogo, barra, "+ Nova linha / Concluir", () -> {
            if (jogo.rascunho == null) {
                jogo.rascunho = new LinhaPropria.Linha();
                jogo.criandoParada = false;
                jogo.aviso = "Clique nas paradas na ordem. A linha custa R$ 8000.";
            } else {
                jogo.concluirLinha();
            }
        });
        botao(jogo, barra, "▣ + Ônibus (R$ 6000)", () -> {
            if (jogo.s.linhas.isEmpty() || jogo.s.dinheiro < 6000) {
                jogo.aviso = "É preciso ter uma linha e R$ 6000.";
                return;
            }
            LinhaPropria.Linha linha = jogo.s.linhas.stream()
                    .min(java.util.Comparator.comparingInt(x -> x.onibus.size())).get();
            jogo.s.dinheiro -= 6000;
            linha.onibus.add(new LinhaPropria.Onibus());
            jogo.aviso = "Ônibus adicionado.";
        });
        botao(jogo, barra, "◷ Velocidade", () ->
                jogo.velocidade = jogo.velocidade == 1 ? 3 : jogo.velocidade == 3 ? 0 : 1);
        botao(jogo, barra, "⌕ Cidade", jogo::buscarCidade);
        botao(jogo, barra, "↺ Recomeçar", () -> {
            if (JOptionPane.showConfirmDialog(jogo, "Apagar o jogo?", "Recomeçar",
                    JOptionPane.YES_NO_OPTION) != 0) return;
            double latitude = jogo.s.lat, longitude = jogo.s.lon;
            jogo.s = new LinhaPropria.Estado();
            jogo.s.lat = latitude;
            jogo.s.lon = longitude;
            jogo.grafo.clear();
            jogo.rascunho = null;
            jogo.pausaAte = 0;
            jogo.limparPrevia();
        });
        return barra;
    }

    private static void botao(LinhaPropria jogo, JPanel painel, String texto, Runnable acao) {
        JButton botao = new JButton(texto);
        botao.setFocusPainted(false);
        botao.setContentAreaFilled(false);
        botao.setOpaque(true);
        botao.setBackground(new Color(0xa8845a));
        botao.setForeground(new Color(0x1f1408));
        botao.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        botao.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED,
                        new Color(0xe0c296), new Color(0x3d2a16)),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        botao.addActionListener(e -> {
            if (!jogo.baixando) acao.run();
            jogo.repaint();
        });
        painel.add(botao);
    }
}
