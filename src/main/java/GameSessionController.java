import java.io.IOException;
import javax.swing.JOptionPane;

/** Gerencia operações de sessão: cidade atual, salvamento e carregamento. */
public final class GameSessionController {
    private GameSessionController() {}

    public static void buscarCidade(LinhaPropria jogo) {
        if (!jogo.s.paradas.isEmpty()
                && JOptionPane.showConfirmDialog(jogo,
                        "Mudar de cidade apaga a partida. Continuar?",
                        "Cidade", JOptionPane.YES_NO_OPTION) != 0) return;

        String nome = JOptionPane.showInputDialog(jogo, "Cidade, estado:");
        if (nome == null || nome.isBlank()) return;

        try {
            MapService.Coordenadas cidade = MapService.buscarCidade(nome);
            jogo.s = new LinhaPropria.Estado();
            jogo.grafo.clear();
            jogo.rascunho = null;
            jogo.pausaAte = 0;
            jogo.s.lat = cidade.latitude();
            jogo.s.lon = cidade.longitude();
            jogo.s.camX = jogo.s.camY = 550;
            jogo.limparPrevia();
            jogo.aviso = "Cidade: " + nome + ". Carregando o primeiro lote…";
        } catch (Exception e) {
            jogo.aviso = "Cidade não encontrada.";
        }
    }

    public static void reiniciar(LinhaPropria jogo) {
        if (JOptionPane.showConfirmDialog(jogo, "Apagar o jogo?", "Recomeçar",
                JOptionPane.YES_NO_OPTION) != 0) return;

        double latitude = jogo.s.lat;
        double longitude = jogo.s.lon;
        jogo.s = new LinhaPropria.Estado();
        jogo.s.lat = latitude;
        jogo.s.lon = longitude;
        jogo.grafo.clear();
        jogo.rascunho = null;
        jogo.pausaAte = 0;
        jogo.limparPrevia();
    }

    public static void salvar(LinhaPropria jogo) {
        try {
            SaveManager.salvar(LinhaPropria.SAVE, jogo.s);
        } catch (IOException e) {
            jogo.aviso = "Não foi possível salvar.";
        }
    }

    public static void abrir(LinhaPropria jogo) {
        if (!LinhaPropria.SAVE.exists()) return;
        try {
            jogo.s = SaveManager.carregar(LinhaPropria.SAVE);
            jogo.s.ruas.forEach(jogo::ligar);
        } catch (Exception e) {
            jogo.aviso = "Não consegui ler a partida salva.";
        }
    }
}
