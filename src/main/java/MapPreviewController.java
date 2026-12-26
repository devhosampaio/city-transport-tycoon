import java.util.*;
import javax.swing.SwingUtilities;
import org.w3c.dom.Document;

/** Gerencia o carregamento antecipado dos mapas dos terrenos vizinhos. */
public final class MapPreviewController {
    private MapPreviewController() {}
    public static void buscar(LinhaPropria jogo){
        if (jogo.s.mapaCompleto) return;
        if(jogo.buscandoPrevia||jogo.baixando||System.currentTimeMillis()<jogo.pausaAte)return;
        // Também recupera saves antigos em que o lote inicial foi marcado como
        // comprado mesmo tendo recebido uma resposta vazia do Overpass.
        boolean primeiro = jogo.s.blocos.isEmpty()
                || (jogo.s.blocos.contains(new LinhaPropria.Bloco(0, 0))
                    && jogo.s.ruas.isEmpty() && jogo.s.predios.isEmpty());
        Set<LinhaPropria.Bloco> faltam=new LinkedHashSet<>();
        if (primeiro) faltam.add(new LinhaPropria.Bloco(0, 0));
        for(LinhaPropria.Bloco o:jogo.s.blocos)for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
            LinhaPropria.Bloco b=new LinhaPropria.Bloco(o.i()+i,o.j()+j);
            if(!jogo.s.blocos.contains(b)&&!jogo.baixados.containsKey(b))faltam.add(b);
        }
        if(faltam.isEmpty())return;
        LinhaPropria.Pt centro=new LinhaPropria.Pt(jogo.s.camX,jogo.s.camY);
        LinhaPropria.Bloco perto=Collections.min(faltam,Comparator.comparingDouble(b->
            new LinhaPropria.Pt((b.i()+.5)*LinhaPropria.T,(b.j()+.5)*LinhaPropria.T).dist(centro)));
        String caixa=jogo.caixa(perto);
        if(primeiro)jogo.aviso="Carregando o seu primeiro lote…";
        jogo.buscandoPrevia=true;
        LinhaPropria.Estado estado=jogo.s;double lat=jogo.s.lat,lon=jogo.s.lon;
        new Thread(()->{
            Document documento=null;String erro="";
            try{documento=jogo.mapa(caixa);}catch(Exception e){erro=String.valueOf(e.getMessage());}
            Document resultado=documento;String motivo=erro;
            SwingUtilities.invokeLater(()->{
                jogo.buscandoPrevia=false;
                if(estado!=jogo.s||lat!=jogo.s.lat||lon!=jogo.s.lon)return;
                if(resultado==null){
                    jogo.pausaAte=System.currentTimeMillis()+5000;jogo.falhas.put(perto,System.currentTimeMillis());
                    jogo.aviso="Não foi possível carregar o lote inicial: "+motivo+". Nova tentativa em instantes.";
                }else if(primeiro){
                    GameInteractionController.liberar(jogo,perto,0,resultado);
                    jogo.aviso="Este é o seu primeiro lote. Toque em Parada para começar.";
                }else{
                    if(!jogo.s.blocos.contains(perto))jogo.baixados.put(perto,resultado);
                    jogo.carregar(resultado,jogo.previa);jogo.construtorCena.invalidar();
                    if(jogo.aviso.startsWith("Mapa não"))jogo.aviso="Mapa carregado.";
                }
            });
        }).start();
    }
    public static void refazerPrevia(LinhaPropria jogo){
        jogo.previa=new LinhaPropria.Estado();jogo.previa.vias.addAll(jogo.s.vias);
        jogo.baixados.keySet().removeAll(jogo.s.blocos);
        new LinkedHashSet<>(jogo.baixados.values()).forEach(d->jogo.carregar(d,jogo.previa));
        jogo.construtorCena.invalidar();
    }
    public static void limpar(LinhaPropria jogo){
        jogo.baixados.clear();jogo.falhas.clear();jogo.previa=new LinhaPropria.Estado();
        jogo.construtorCena.invalidar();
    }
}