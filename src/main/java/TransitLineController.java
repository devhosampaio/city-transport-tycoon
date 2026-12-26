import java.awt.Color;
import java.util.List;

/** Regras de criação de linhas, cálculo de rotas e custo inicial. */
public final class TransitLineController {
    private TransitLineController() {}

    public static List<LinhaPropria.Pt> caminho(
            LinhaPropria jogo, LinhaPropria.Pt origem, LinhaPropria.Pt destino) {
        return PathFinder.caminho(jogo.grafo, origem, destino);
    }

    public static void concluir(LinhaPropria jogo) {
        LinhaPropria.Linha linha = jogo.rascunho;
        jogo.rascunho = null;

        if (linha.paradas.size() < 2) {
            jogo.aviso = "Uma linha precisa de 2 paradas.";
            return;
        }

        for (int i = 1; i < linha.paradas.size(); i++) {
            List<LinhaPropria.Pt> trecho = caminho(
                    jogo, linha.paradas.get(i - 1).p, linha.paradas.get(i).p);
            if (trecho == null) {
                jogo.aviso = "Não há rua ligando essas paradas.";
                return;
            }
            linha.rota.addAll(trecho);
        }

        if (jogo.s.dinheiro < 8000) {
            jogo.aviso = "A linha custa R$ 8000.";
            return;
        }

        jogo.s.dinheiro -= 8000;
        Color[] cores = {
            new Color(0xd7263d), new Color(0x1b6ef3),
            new Color(0x12915a), new Color(0x8a3ffc)
        };
        linha.cor = cores[jogo.s.linhas.size() % cores.length];
        linha.onibus.add(new LinhaPropria.Onibus());
        jogo.s.linhas.add(linha);
        jogo.aviso = "Linha criada.";
    }
}
