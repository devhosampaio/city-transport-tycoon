/** Gerencia a frota de veículos da empresa de transporte. */
public final class TransitFleetController {
    private static final double CUSTO_ONIBUS = 6000;

    private TransitFleetController() {}

    public static void adicionarOnibus(LinhaPropria jogo) {
        if (jogo.s.linhas.isEmpty() || jogo.s.dinheiro < CUSTO_ONIBUS) {
            jogo.aviso = "É preciso ter uma linha e R$ 6000.";
            return;
        }

        LinhaPropria.Linha linha = jogo.s.linhas.stream()
                .min(java.util.Comparator.comparingInt(l -> l.onibus.size()))
                .orElse(null);

        if (linha == null) {
            jogo.aviso = "Não há uma linha disponível para receber o ônibus.";
            return;
        }

        jogo.s.dinheiro -= CUSTO_ONIBUS;
        linha.onibus.add(new LinhaPropria.Onibus());
        jogo.aviso = "Ônibus adicionado.";
    }
}
