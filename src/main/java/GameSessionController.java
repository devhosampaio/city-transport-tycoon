import java.io.IOException;
import java.util.List;
import javax.swing.*;
import org.w3c.dom.Document;

/** Gerencia cidade atual, carregamento e salvamento da partida. */
public final class GameSessionController {
    private GameSessionController() {}

    /** Inicia a cidade sem baixar seus dados por inteiro. Os blocos são carregados
     * sob demanda pelo MapPreviewController enquanto o jogador explora o mapa. */
    public static void iniciarCidadeProgressiva(LinhaPropria jogo, MapService.Cidade cidade) {
        jogo.limparPrevia();
        jogo.buscandoPrevia = false;
        jogo.baixando = false;
        jogo.s = new LinhaPropria.Estado();
        jogo.s.lat = cidade.latitude();
        jogo.s.lon = cidade.longitude();
        jogo.s.camX = 550;
        jogo.s.camY = 550;
        jogo.s.cidade = cidade.nome() + ", " + cidade.estado();
        jogo.s.mapaCompleto = false;
        jogo.s.versaoImplantacaoPredios = 2;
        jogo.grafo.clear();
        jogo.rascunho = null;
        jogo.pausaAte = 0;
        jogo.filtro = null;
        jogo.aviso = "Cidade localizada. Baixando a primeira área do mapa...";
        jogo.salvar();
    }

    public static void iniciarCidade(LinhaPropria jogo, MapService.Cidade cidade,
            Document documento) {
        jogo.limparPrevia();
        jogo.buscandoPrevia = false;
        jogo.baixando = false;
        jogo.s = new LinhaPropria.Estado();
        jogo.s.lat = cidade.latitude();
        jogo.s.lon = cidade.longitude();
        jogo.s.camX = 550;
        jogo.s.camY = 550;
        jogo.s.cidade = cidade.nome() + ", " + cidade.estado();
        jogo.s.mapaCompleto = true;
        jogo.s.versaoImplantacaoPredios = 2;
        jogo.s.blocos.add(new LinhaPropria.Bloco(0, 0));
        jogo.grafo.clear();
        jogo.rascunho = null;
        jogo.pausaAte = 0;
        jogo.filtro = null;
        jogo.carregar(documento);
        jogo.construtorCena.invalidar();
        jogo.aviso = "Mapa completo de " + jogo.s.cidade + " carregado. Escolha onde começar.";
        jogo.salvar();
    }

    public static void buscarCidade(LinhaPropria jogo) {
        JTextField cidade = new JTextField(16);
        JTextField estado = new JTextField(16);
        JPanel painel = new JPanel(new java.awt.GridLayout(0, 1, 4, 4));
        painel.add(new JLabel("Cidade:")); painel.add(cidade);
        painel.add(new JLabel("Estado:")); painel.add(estado);
        if (JOptionPane.showConfirmDialog(jogo, painel, "Carregar outra cidade",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        if (cidade.getText().isBlank() || estado.getText().isBlank()) return;
        if (JOptionPane.showConfirmDialog(jogo,
                "A partida atual será substituída pela nova cidade. Continuar?",
                "Trocar de cidade", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        jogo.baixando = true;
        jogo.aviso = "Baixando o mapa completo...";
        new SwingWorker<Void, String>() {
            @Override protected Void doInBackground() throws Exception {
                MapService.Cidade local = MapService.buscarCidade(cidade.getText(), estado.getText());
                GameSessionController.iniciarCidadeProgressiva(jogo, local);
                return null;
            }
            @Override protected void process(List<String> mensagens) {
                if (!mensagens.isEmpty()) jogo.aviso = mensagens.get(mensagens.size()-1);
            }
            @Override protected void done() {
                try { get(); }
                catch (Exception erro) {
                    Throwable causa = erro.getCause() == null ? erro : erro.getCause();
                    jogo.aviso = "Falha ao carregar cidade: " + causa.getMessage();
                } finally {
                    jogo.baixando = false;
                }
                jogo.repaint();
            }
        }.execute();
    }

    public static void reiniciar(LinhaPropria jogo) {
        if (JOptionPane.showConfirmDialog(jogo, "Apagar o jogo?", "Recomeçar",
                JOptionPane.YES_NO_OPTION) != 0) return;
        if (jogo.s.mapaCompleto) {
            LinhaPropria.Estado anterior = jogo.s;
            LinhaPropria.Estado novo = new LinhaPropria.Estado();
            novo.lat = anterior.lat; novo.lon = anterior.lon;
            novo.cidade = anterior.cidade; novo.mapaCompleto = true;
            novo.ruas.addAll(anterior.ruas);
            if (anterior.viasOnibus != null) novo.viasOnibus.addAll(anterior.viasOnibus);
            novo.predios.addAll(anterior.predios);
            novo.vias.addAll(anterior.vias); novo.blocos.add(new LinhaPropria.Bloco(0,0));
            jogo.s = novo;
            jogo.grafo.clear();
            jogo.s.ruas.forEach(jogo::ligar);
        } else {
            double latitude = jogo.s.lat, longitude = jogo.s.lon;
            jogo.s = new LinhaPropria.Estado();
            jogo.s.lat = latitude; jogo.s.lon = longitude;
            jogo.grafo.clear();
        }
        jogo.rascunho = null;
        jogo.pausaAte = 0;
        jogo.limparPrevia();
        jogo.construtorCena.invalidar();
        jogo.salvar();
    }

    public static void salvar(LinhaPropria jogo) {
        try { SaveManager.salvar(LinhaPropria.SAVE, jogo.s); }
        catch (IOException e) { jogo.aviso = "Não foi possível salvar."; }
    }

    public static void abrir(LinhaPropria jogo) {
        if (!LinhaPropria.SAVE.exists()) return;
        try {
            jogo.s = SaveManager.carregar(LinhaPropria.SAVE);
            if (jogo.s.viasOnibus == null) jogo.s.viasOnibus = new java.util.ArrayList<>();
            if (jogo.s.versaoImplantacaoPredios < 2) {
                java.util.List<LinhaPropria.Predio> ajustados = new java.util.ArrayList<>();
                for (LinhaPropria.Predio predio : jogo.s.predios) {
                    LinhaPropria.Pt[] base = predio.base();
                    double cx = 0, cy = 0;
                    for (LinhaPropria.Pt ponto : base) { cx += ponto.x(); cy += ponto.y(); }
                    cx /= base.length; cy /= base.length;
                    LinhaPropria.Pt[] menor = new LinhaPropria.Pt[base.length];
                    for (int i = 0; i < base.length; i++)
                        menor[i] = new LinhaPropria.Pt(cx + (base[i].x() - cx) * 0.72,
                                cy + (base[i].y() - cy) * 0.72);
                    ajustados.add(new LinhaPropria.Predio(menor, predio.altura(),
                            predio.tipo(), predio.nome()));
                }
                jogo.s.predios.clear();
                jogo.s.predios.addAll(ajustados);
                jogo.s.versaoImplantacaoPredios = 2;
                jogo.construtorCena.invalidar();
            }
            if (!jogo.s.viasOnibus.isEmpty()) jogo.s.viasOnibus.forEach(jogo::ligar);
            else jogo.s.ruas.forEach(jogo::ligar);
        } catch (Exception e) {
            jogo.aviso = "Não consegui ler a partida salva.";
        }
    }
}
