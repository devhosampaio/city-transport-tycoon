import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.*;

/** Inicialização da cidade, janela Swing e temporizadores da simulação. */
public final class GameWindow {
    private GameWindow() {}

    public static void iniciar() {
        SwingUtilities.invokeLater(GameWindow::prepararInicio);
    }

    private static void prepararInicio() {
        LinhaPropria jogo = new LinhaPropria();
        if (LinhaPropria.SAVE.isFile()) {
            Object[] opcoes = {"Continuar partida", "Escolher outra cidade", "Sair"};
            int escolha = JOptionPane.showOptionDialog(null,
                    "Já existe uma partida salva.", "Linha Própria",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                    null, opcoes, opcoes[0]);
            if (escolha == 0) {
                jogo.abrir();
                mostrarJogo(jogo);
                return;
            }
            if (escolha != 1) return;
        }
        solicitarCidade(jogo);
    }

    private static void solicitarCidade(LinhaPropria jogo) {
        JTextField cidade = new JTextField("Teresina", 18);
        JTextField estado = new JTextField("Piauí", 18);
        JPanel campos = new JPanel(new GridLayout(0, 1, 4, 4));
        campos.add(new JLabel("Nome da cidade:"));
        campos.add(cidade);
        campos.add(new JLabel("Estado:"));
        campos.add(estado);
        int resposta = JOptionPane.showConfirmDialog(null, campos,
                "Escolha sua cidade", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (resposta != JOptionPane.OK_OPTION) return;
        if (cidade.getText().isBlank() || estado.getText().isBlank()) {
            JOptionPane.showMessageDialog(null, "Informe a cidade e o estado.");
            solicitarCidade(jogo);
            return;
        }
        baixarCidade(jogo, cidade.getText().trim(), estado.getText().trim());
    }

    private static void baixarCidade(LinhaPropria jogo, String nome, String estado) {
        JFrame carregamento = new JFrame("Preparando sua cidade");
        carregamento.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        JLabel status = new JLabel("Localizando a cidade no OpenStreetMap...");
        JProgressBar progresso = new JProgressBar();
        progresso.setIndeterminate(true);
        JPanel painel = new JPanel(new GridLayout(0, 1, 8, 8));
        painel.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        painel.add(status);
        painel.add(progresso);
        carregamento.add(painel);
        carregamento.setSize(440, 115);
        carregamento.setLocationRelativeTo(null);
        carregamento.setVisible(true);

        SwingWorker<Void, String> tarefa = new SwingWorker<>() {
            @Override protected Void doInBackground() throws Exception {
                MapService.Cidade local = MapService.buscarCidade(nome, estado);
                publish("Baixando ruas, avenidas e construções de " + nome + "...");
                org.w3c.dom.Document mapa = MapService.baixarCidade(local,
                        mensagem -> publish(mensagem));
                GameSessionController.iniciarCidade(jogo, local, mapa);
                return null;
            }

            @Override protected void process(List<String> mensagens) {
                if (!mensagens.isEmpty()) status.setText(mensagens.get(mensagens.size() - 1));
            }

            @Override protected void done() {
                carregamento.dispose();
                try {
                    get();
                    mostrarJogo(jogo);
                } catch (Exception erro) {
                    Throwable causa = erro.getCause() == null ? erro : erro.getCause();
                    JOptionPane.showMessageDialog(null,
                            "Não foi possível preparar a cidade.\n" + causa.getMessage(),
                            "Erro ao carregar mapa", JOptionPane.ERROR_MESSAGE);
                    solicitarCidade(jogo);
                }
            }
        };
        tarefa.execute();
    }

    private static void mostrarJogo(LinhaPropria jogo) {
        JFrame janela = new JFrame("Linha Própria" +
                (jogo.s.cidade == null || jogo.s.cidade.isBlank() ? "" : " — " + jogo.s.cidade));
        janela.add(jogo);
        janela.add(GameToolbar.criar(jogo), BorderLayout.SOUTH);
        janela.pack();
        janela.setLocationRelativeTo(null);
        janela.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        janela.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) {
                jogo.salvar();
            }
        });
        janela.setVisible(true);

        // Partidas antigas ainda podem precisar do carregamento por blocos.
        new Timer(2500, e -> jogo.buscarPrevia()).start();
        long[] antes = {System.nanoTime()};
        new Timer(30, e -> {
            long agora = System.nanoTime();
            jogo.passo(Math.min((agora - antes[0]) / 1e9, 0.1) * jogo.velocidade);
            antes[0] = agora;
            jogo.repaint();
        }).start();
    }
}
