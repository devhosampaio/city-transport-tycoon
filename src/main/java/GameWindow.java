import java.awt.*;
import java.awt.event.*;
import java.util.List;
import javax.swing.*;

/** Inicialização da cidade, menu principal, janela Swing e temporizadores. */
public final class GameWindow {
    private static final Color DESTAQUE = new Color(236, 160, 65);
    private GameWindow() {}

    public static void iniciar() {
        BackgroundMusic.start();
        SwingUtilities.invokeLater(GameWindow::mostrarMenu);
    }

    private static void mostrarMenu() {
        JFrame janela = new JFrame("City Transport Tycoon");
        janela.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        janela.setMinimumSize(new Dimension(900, 600));
        janela.setSize(1120, 720);
        janela.setLocationRelativeTo(null);

        JPanel fundo = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                int w = getWidth(), h = getHeight();
                g.setPaint(new GradientPaint(0, 0, new Color(12, 22, 29),
                        w, h, new Color(39, 59, 62)));
                g.fillRect(0, 0, w, h);
                g.setColor(new Color(8, 16, 21, 105));
                int base = (int)(h * .72);
                int[] alturas = {105,160,125,220,145,185,115,250,150,195,130,175};
                int x = 0;
                for (int altura : alturas) {
                    int largura = 75 + (x / 80 % 3) * 18;
                    g.fillRect(x, base - altura, largura, altura + 90);
                    x += largura - 8;
                }
                Polygon avenida = new Polygon(
                        new int[]{(int)(w*.58),(int)(w*.73),w+80,w+80},
                        new int[]{h,h,(int)(h*.70),(int)(h*.70)},4);
                g.setColor(new Color(9,15,19,190));
                g.fillPolygon(avenida);
                g.setColor(new Color(242,192,112,170));
                g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND, 1, new float[]{18,24}, 0));
                g.drawLine((int)(w*.78),h,w+20,(int)(h*.70));
                g.dispose();
            }
        };

        JPanel conteudo = new JPanel();
        conteudo.setOpaque(false);
        conteudo.setLayout(new BoxLayout(conteudo, BoxLayout.Y_AXIS));
        conteudo.setBorder(BorderFactory.createEmptyBorder(34,48,34,48));
        conteudo.setPreferredSize(new Dimension(460,500));

        JLabel marca = new JLabel("CITY TRANSPORT");
        marca.setFont(new Font("SansSerif",Font.BOLD,17));
        marca.setForeground(DESTAQUE);
        marca.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel titulo = new JLabel("<html>CITY<br>TRANSPORT<br><span style='color:#eca045'>TYCOON</span></html>");
        titulo.setFont(new Font("SansSerif",Font.BOLD,48));
        titulo.setForeground(new Color(245,247,242));
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitulo = new JLabel("<html>Construa sua cidade. Planeje suas linhas.<br>Conecte pessoas e transforme a mobilidade.</html>");
        subtitulo.setFont(new Font("SansSerif",Font.PLAIN,15));
        subtitulo.setForeground(new Color(194,207,205));
        subtitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        conteudo.add(marca);
        conteudo.add(Box.createVerticalStrut(20));
        conteudo.add(titulo);
        conteudo.add(Box.createVerticalStrut(18));
        conteudo.add(subtitulo);
        conteudo.add(Box.createVerticalStrut(42));

        JButton novo = botao("NOVA PARTIDA", true);
        novo.addActionListener(e -> {
            LinhaPropria jogo = new LinhaPropria();
            janela.dispose();
            solicitarCidade(jogo);
        });
        JButton continuar = botao("CONTINUAR", false);
        continuar.setEnabled(LinhaPropria.SAVE.isFile());
        continuar.addActionListener(e -> {
            LinhaPropria jogo = new LinhaPropria();
            jogo.abrir();
            janela.dispose();
            mostrarJogo(jogo);
        });
        JButton sair = botao("SAIR DO JOGO", false);
        sair.addActionListener(e -> System.exit(0));

        conteudo.add(novo);
        conteudo.add(Box.createVerticalStrut(12));
        conteudo.add(continuar);
        conteudo.add(Box.createVerticalStrut(12));
        conteudo.add(sair);
        conteudo.add(Box.createVerticalGlue());

        JLabel rodape = new JLabel("SIMULADOR DE TRANSPORTE URBANO");
        rodape.setFont(new Font("SansSerif",Font.BOLD,10));
        rodape.setForeground(new Color(143,164,163));
        rodape.setAlignmentX(Component.LEFT_ALIGNMENT);
        conteudo.add(rodape);

        GridBagConstraints c = new GridBagConstraints();
        c.gridx=0; c.gridy=0; c.weightx=1; c.weighty=1;
        c.anchor=GridBagConstraints.WEST;
        c.insets=new Insets(0,55,0,0);
        fundo.add(conteudo,c);
        janela.setContentPane(fundo);
        janela.setVisible(true);
    }

    private static JButton botao(String texto, boolean primario) {
        JButton b = new JButton(texto);
        b.setFont(new Font("SansSerif",Font.BOLD,13));
        b.setForeground(primario ? new Color(25,30,30) : new Color(235,240,235));
        b.setBackground(primario ? DESTAQUE : new Color(28,44,51));
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(primario ? DESTAQUE : new Color(76,96,98)),
                BorderFactory.createEmptyBorder(13,18,13,18)));
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setMaximumSize(new Dimension(310,48));
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private static void solicitarCidade(LinhaPropria jogo) {
        JTextField cidade = new JTextField("Teresina",18);
        JTextField estado = new JTextField("Piauí",18);
        JPanel campos = new JPanel(new GridLayout(0,1,4,4));
        campos.add(new JLabel("Nome da cidade:"));
        campos.add(cidade);
        campos.add(new JLabel("Estado:"));
        campos.add(estado);
        int resposta = JOptionPane.showConfirmDialog(null,campos,
                "Nova partida — escolha sua cidade",JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        if (resposta != JOptionPane.OK_OPTION) { mostrarMenu(); return; }
        if (cidade.getText().isBlank() || estado.getText().isBlank()) {
            JOptionPane.showMessageDialog(null,"Informe a cidade e o estado.");
            solicitarCidade(jogo);
            return;
        }
        baixarCidade(jogo,cidade.getText().trim(),estado.getText().trim());
    }

    private static void baixarCidade(LinhaPropria jogo,String nome,String estado) {
        JFrame carregamento = new JFrame("Preparando sua cidade");
        carregamento.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        JLabel status = new JLabel("Localizando a cidade no OpenStreetMap...");
        JProgressBar progresso = new JProgressBar();
        progresso.setIndeterminate(true);
        JPanel painel = new JPanel(new GridLayout(0,1,8,8));
        painel.setBorder(BorderFactory.createEmptyBorder(18,22,18,22));
        painel.add(status);
        painel.add(progresso);
        carregamento.add(painel);
        carregamento.setSize(440,115);
        carregamento.setLocationRelativeTo(null);
        carregamento.setVisible(true);

        SwingWorker<Void,String> tarefa = new SwingWorker<>() {
            @Override protected Void doInBackground() throws Exception {
                MapService.Cidade local = MapService.buscarCidade(nome,estado);
                publish("Cidade localizada. Preparando o carregamento progressivo...");
                GameSessionController.iniciarCidadeProgressiva(jogo,local);
                return null;
            }
            @Override protected void process(List<String> mensagens) {
                if (!mensagens.isEmpty()) status.setText(mensagens.get(mensagens.size()-1));
            }
            @Override protected void done() {
                carregamento.dispose();
                try { get(); mostrarJogo(jogo); }
                catch (Exception erro) {
                    Throwable causa = erro.getCause()==null ? erro : erro.getCause();
                    JOptionPane.showMessageDialog(null,
                            "Não foi possível preparar a cidade.\n"+causa.getMessage(),
                            "Erro ao carregar mapa",JOptionPane.ERROR_MESSAGE);
                    mostrarMenu();
                }
            }
        };
        tarefa.execute();
    }

    private static void mostrarJogo(LinhaPropria jogo) {
        JFrame janela = new JFrame("City Transport Tycoon"+
                (jogo.s.cidade==null || jogo.s.cidade.isBlank() ? "" : " — "+jogo.s.cidade));
        janela.add(jogo);
        janela.add(GameToolbar.criar(jogo),BorderLayout.SOUTH);
        janela.pack();
        janela.setLocationRelativeTo(null);
        janela.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        janela.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { jogo.salvar(); }
        });
        janela.setVisible(true);
        jogo.buscarPrevia(); // inicia o download do primeiro lote assim que a partida abre\n        new Timer(2500,e -> jogo.buscarPrevia()).start();
        long[] antes={System.nanoTime()};
        new Timer(30,e -> {
            long agora=System.nanoTime();
            jogo.passo(Math.min((agora-antes[0])/1e9,0.1)*jogo.velocidade);
            antes[0]=agora;
            jogo.repaint();
        }).start();
    }
}