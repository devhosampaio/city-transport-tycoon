import java.awt.Point;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import org.w3c.dom.Document;

/** Coordena cliques, criação/remoção de paradas e compra de terrenos. */
public final class GameInteractionController {
    private GameInteractionController() {}
    public static void clicar(LinhaPropria jogo, Point ponto, boolean direito) {
        LinhaPropria.Pt mundo=jogo.mundo(ponto);
        LinhaPropria.Bloco bloco=LinhaPropria.bloco(mundo);
        // O ícone da parada é desenhado acima do ponto geográfico.
        // A área clicável acompanha o ícone inteiro, não apenas a base do poste.
        LinhaPropria.Parada perto=jogo.s.paradas.stream()
                .filter(p -> {
                    java.awt.geom.Point2D tela = WorldRenderer.tela(jogo, p.p, 0);
                    return Math.abs(tela.getX() - ponto.x) <= 20
                            && ponto.y >= tela.getY() - 44
                            && ponto.y <= tela.getY() + 5;
                })
                .min(java.util.Comparator.comparingDouble(p -> {
                    java.awt.geom.Point2D tela = WorldRenderer.tela(jogo, p.p, 0);
                    return Math.pow(tela.getX() - ponto.x, 2)
                            + Math.pow(tela.getY() - 25 - ponto.y, 2);
                }))
                .orElse(null);
        if(direito){
            if(perto!=null&&jogo.rascunho==null){jogo.s.paradas.remove(perto);jogo.s.linhas.removeIf(l->l.paradas.contains(perto));}
        }else if(jogo.rascunho!=null){
            if(perto!=null&&(jogo.rascunho.paradas.isEmpty()||jogo.rascunho.paradas.get(jogo.rascunho.paradas.size()-1)!=perto)){
                jogo.rascunho.paradas.add(perto);
                jogo.aviso=jogo.rascunho.paradas.size()+" parada(s). Toque em Concluir.";
            }else if(perto==null){
                jogo.aviso="Clique diretamente no ícone de uma parada para adicioná-la à linha.";
            }
        }else if(!jogo.s.blocos.contains(bloco))comprar(jogo,bloco);
        else if(jogo.criandoParada){
            LinhaPropria.Pt no=jogo.maisPerto(mundo);
            if(no==null||no.dist(mundo)>80)jogo.aviso="Clique mais perto de uma rua.";
            else jogo.s.paradas.add(new LinhaPropria.Parada(no));
        }
        jogo.repaint();
    }
    public static void comprar(LinhaPropria jogo,LinhaPropria.Bloco bloco){
        if(jogo.baixando||jogo.s.blocos.isEmpty())return;
        double valor=jogo.preco();
        if(!jogo.vizinho(bloco)){jogo.aviso="Compre antes um bloco vizinho.";return;}
        if(jogo.s.dinheiro<valor){jogo.aviso="Dinheiro insuficiente.";return;}
        if(JOptionPane.showConfirmDialog(jogo,"Comprar por R$ "+(int)valor+"?","Bloco",JOptionPane.YES_NO_OPTION)!=0)return;
        if (jogo.s.mapaCompleto) {
            jogo.s.blocos.add(bloco);
            jogo.s.dinheiro -= valor;
            jogo.construtorCena.invalidar();
            jogo.aviso = "Terreno comprado. O mapa da cidade já está pré-carregado.";
            jogo.salvar();
            return;
        }
        Document pronto=jogo.baixados.get(bloco);
        if(pronto!=null){liberar(jogo,bloco,valor,pronto);return;}
        jogo.baixando=true;jogo.aviso="Baixando ruas e prédios...";
        String caixa=jogo.caixa(bloco);
        new Thread(()->{
            try{
                Document d=jogo.mapa(caixa);
                SwingUtilities.invokeLater(()->{liberar(jogo,bloco,valor,d);jogo.baixando=false;});
            }catch(Exception e){
                SwingUtilities.invokeLater(()->{jogo.aviso="Falha ao baixar o mapa ("+e.getMessage()+"). Tente de novo.";jogo.baixando=false;});
            }
        }).start();
    }
    public static void liberar(LinhaPropria jogo,LinhaPropria.Bloco bloco,double valor,Document documento){
        jogo.filtro=bloco;jogo.carregar(documento);jogo.filtro=null;
        jogo.s.blocos.add(bloco);jogo.s.dinheiro-=valor;
        MapPreviewController.refazerPrevia(jogo);
        jogo.aviso="Bloco liberado. Toque em Parada para criar pontos.";
    }
}