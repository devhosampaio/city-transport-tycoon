import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import org.w3c.dom.*;

public class LinhaPropria extends JPanel {
    static final double T = 1100; // lado do bloco em metros
    static final File SAVE = new File(System.getProperty("user.home"), ".linhapropria.sav");

    record Pt(double x, double y) implements Serializable {
        double dist(Pt o) { return Math.hypot(x - o.x, y - o.y); }
    }
    record Bloco(int i, int j) implements Serializable {}
    record Predio(Pt[] base, double altura, String tipo, String nome) implements Serializable {
        Predio(Pt[] base, double altura) { this(base, altura, "comercial", ""); }
    }
    static class Parada implements Serializable { Pt p; double fila; Parada(Pt p) { this.p = p; } }
    static class Onibus implements Serializable { double d, espera, rumo; int sentido = 1, carga; Parada ultima; }
    static class Linha implements Serializable {
        List<Parada> paradas = new ArrayList<>(); List<Pt> rota = new ArrayList<>(); List<Onibus> onibus = new ArrayList<>(); Color cor;
    }
    static class Estado implements Serializable {
        // Mantém a leitura dos arquivos de save criados antes dos novos campos de cidade.
        private static final long serialVersionUID = 4223917203131529852L;
        double lat = -5.089, lon = -42.803, dinheiro = 30000, camX = 550, camY = 550;
        int entregues;
        String cidade = "";
        boolean mapaCompleto;
        int versaoImplantacaoPredios;
        Set<Bloco> blocos = new HashSet<>();
        Set<Long> vias = new HashSet<>();
        List<Pt[]> ruas = new ArrayList<>();
        List<Pt[]> viasOnibus = new ArrayList<>();
        List<Predio> predios = new ArrayList<>();
        List<Parada> paradas = new ArrayList<>();
        List<Linha> linhas = new ArrayList<>();
    }

    Estado s = new Estado();
    final transient Map<Bloco, Document> baixados = new HashMap<>(); // blocos ainda não comprados
    final transient Map<Bloco, Long> falhas = new HashMap<>();
    transient Estado previa = new Estado();
    boolean buscandoPrevia;
    long pausaAte; // espera depois de uma falha
    final Map<Pt, List<Pt>> grafo = new HashMap<>();
    final Camera camera = new Camera();
    static final int PIXEL = 1; // renderização em resolução nativa, sem ampliar pixels
    Point mouse, arrasto;
    boolean criandoParada, baixando;
    Linha rascunho;
    int velocidade = 1;
    String aviso = "Carregando o seu primeiro lote…";

    LinhaPropria() {
        GameInputController.registrar(this);
        setPreferredSize(new Dimension(1200, 750));
    }

    // A câmera concentra projeção isométrica, conversão e navegação.
    
    Pt mundo(Point p) {
        double[] coordenadas = camera.telaParaMundo(p, s.camX, s.camY, getWidth(), getHeight());
        return new Pt(coordenadas[0], coordenadas[1]);
    }
    static Bloco bloco(Pt p) { return LandController.bloco(p); }
    double preco() { return LandController.preco(s); }
    boolean vizinho(Bloco b) { return LandController.vizinho(s, b); }

    void clicar(Point ponto,boolean direito){GameInteractionController.clicar(this,ponto,direito);}
    void comprar(Bloco b){GameInteractionController.comprar(this,b);}
    void liberar(Bloco b,double valor,Document d){GameInteractionController.liberar(this,b,valor,d);}

    double lat(double y) { return MapCoordinates.latitude(this, y); }
    double lon(double x) { return MapCoordinates.longitude(this, x); }
    String caixa(Bloco b) { return MapCoordinates.caixa(this, b); }
    Document mapa(String caixa) throws Exception { return MapCoordinates.baixar(caixa); }

    // baixa, um por vez, os blocos à venda que estão perto do centro da tela
    void buscarPrevia(){MapPreviewController.buscar(this);}
    void refazerPrevia(){MapPreviewController.refazerPrevia(this);}
    void limparPrevia(){MapPreviewController.limpar(this);}

    Bloco filtro; // quando definido, só entra o que toca este bloco
    void carregar(Document d) { MapDataController.carregar(this, d, s); }
    void carregar(Document d, Estado alvo) { MapDataController.carregar(this, d, alvo); }
    void ligar(Pt[] r) { MapDataController.ligar(this, r); }
    Pt maisPerto(Pt p) { return LandController.maisPerto(grafo, p); }

    List<Pt> caminho(Pt de, Pt para) {
        return TransitLineController.caminho(this, de, para);
    }

    void concluirLinha() {
        TransitLineController.concluir(this);
    }

    static double comprimento(List<Pt> r) {
        return SimulationEngine.comprimento(r);
    }

    static Pt em(List<Pt> r, double d) {
        return SimulationEngine.em(r, d);
    }

    void passo(double dt) {
        SimulationEngine.atualizar(s, dt);
    }

    
    
    

    final WorldSceneBuilder construtorCena = new WorldSceneBuilder();

    List<WorldSceneBuilder.Cena> cena() {
        return construtorCena.construir(this);
    }

    void mundoPixelado(Graphics2D g){WorldRenderer.desenharMundo(g,this);}

    protected void paintComponent(Graphics gr) {
        super.paintComponent(gr);
        Graphics2D g = (Graphics2D) gr.create();
        // Desenha diretamente na resolução da janela. O antigo buffer em 1/3
        // da resolução era a causa principal do aspecto pixelado da cena.
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        mundoPixelado(g);
        GameHudRenderer.desenhar(g, this);
        g.dispose();
    }

    void buscarCidade() { GameSessionController.buscarCidade(this); }
    void salvar() { GameSessionController.salvar(this); }
    void abrir() { GameSessionController.abrir(this); }

}
