import java.awt.*;
import java.awt.geom.*;
import java.util.*;

/**
 * Utilitários de desenho do mundo isométrico.
 * Mantém projeção e construção das formas junto às operações gráficas.
 */
public final class WorldRenderer {
    private WorldRenderer() {}

    static Point2D tela(LinhaPropria jogo, LinhaPropria.Pt p, double h) {
        return jogo.camera.mundoParaTela(p.x(), p.y(), h, jogo.s.camX, jogo.s.camY,
                jogo.getWidth(), jogo.getHeight());
    }

    static Path2D forma(LinhaPropria jogo, double h, LinhaPropria.Pt... pts) {
        Path2D f = new Path2D.Double();
        for (int i = 0; i < pts.length; i++) {
            Point2D q = tela(jogo, pts[i], h);
            if (i == 0) f.moveTo(q.getX(), q.getY()); else f.lineTo(q.getX(), q.getY());
        }
        return f;
    }

    static Path2D quadrado(LinhaPropria jogo, LinhaPropria.Bloco b) {
        Path2D f = forma(jogo, 0,
                new LinhaPropria.Pt(b.i() * LinhaPropria.T, b.j() * LinhaPropria.T),
                new LinhaPropria.Pt((b.i() + 1) * LinhaPropria.T, b.j() * LinhaPropria.T),
                new LinhaPropria.Pt((b.i() + 1) * LinhaPropria.T, (b.j() + 1) * LinhaPropria.T),
                new LinhaPropria.Pt(b.i() * LinhaPropria.T, (b.j() + 1) * LinhaPropria.T));
        f.closePath();
        return f;
    }

    static void solido(LinhaPropria jogo, Graphics2D g, LinhaPropria.Pt[] base,
            double de, double ate, Color parede, Color topo, boolean janelas) {
        Integer[] ordem = new Integer[base.length];
        for (int i = 0; i < ordem.length; i++) ordem[i] = i;
        Arrays.sort(ordem, Comparator.comparingDouble(i ->
                -(base[i].x() + base[i].y() + base[(i + 1) % base.length].x()
                        + base[(i + 1) % base.length].y())));
        for (int i : ordem) {
            LinhaPropria.Pt a = base[i], b = base[(i + 1) % base.length];
            Path2D f = forma(jogo, de, a, b);
            Point2D p1 = tela(jogo, b, ate), p2 = tela(jogo, a, ate);
            f.lineTo(p1.getX(), p1.getY()); f.lineTo(p2.getX(), p2.getY()); f.closePath();
            boolean sombra = Math.abs(a.x() - b.x()) < Math.abs(a.y() - b.y());
            RenderAssets.face(g, f, sombra ? parede.darker() : parede);
            if (!janelas || jogo.camera.getZoom() < 0.5) continue;
            int n = (int) (a.dist(b) / 9);
            g.setColor(new Color(sombra ? 0x2c4a63 : 0x5d93b8));
            for (double h = de + 3; h + 3 <= ate; h += 6)
                for (int k = 1; k < n; k++) {
                    Point2D q = tela(jogo,
                            new LinhaPropria.Pt(a.x() + (b.x() - a.x()) * k / n,
                                    a.y() + (b.y() - a.y()) * k / n), h + 1.5);
                    g.fillRect((int) q.getX() - 1, (int) q.getY() - 2, 4, 5);
                }
        }
        RenderAssets.face(g, forma(jogo, ate, base), topo);
    }

    public static void desenharMundo(Graphics2D g,LinhaPropria jogo){
        g.setColor(new Color(0x3f7427));g.fillRect(0,0,jogo.getWidth(),jogo.getHeight());
        Point2D origem=tela(jogo,new LinhaPropria.Pt(0,0),0);
        g.setPaint(new TexturePaint(RenderAssets.GRAMA,new Rectangle2D.Double(origem.getX(),origem.getY(),48,48)));
        g.fillRect(0,0,jogo.getWidth(),jogo.getHeight());
        float via=(float)(13*jogo.camera.getZoom());
        java.util.List<LinhaPropria.Pt[]> ruas=juntar(jogo.s.ruas,jogo.previa.ruas);
        java.util.List<Path2D> ruasVisiveis=new ArrayList<>();
        for(LinhaPropria.Pt[] rua:ruas)
            if(ruaVisivel(jogo,rua))ruasVisiveis.add(forma(jogo,0,rua));
        // Calçadas contínuas dos dois lados de cada via.
        g.setStroke(new BasicStroke((float)(via+20*jogo.camera.getZoom()),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xbebdb5));
        for(Path2D rua:ruasVisiveis)g.draw(rua);
        // Meio-fio delimitando a pista.
        g.setStroke(new BasicStroke((float)(via+10*jogo.camera.getZoom()),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x777773));
        for(Path2D rua:ruasVisiveis)g.draw(rua);
        // Asfalto.
        g.setStroke(new BasicStroke(via,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x55555c));
        for(Path2D rua:ruasVisiveis)g.draw(rua);
        g.setStroke(new BasicStroke(4));
        for(LinhaPropria.Linha l:jogo.s.linhas){g.setColor(l.cor);g.draw(forma(jogo,0,l.rota.toArray(LinhaPropria.Pt[]::new)));}
        for(WorldSceneBuilder.Cena c:jogo.cena()){
            Point2D q=tela(jogo,c.predio()!=null?c.predio().base()[0]:c.arvore(),0);
            if(q.getX() < -200||q.getX()>jogo.getWidth()+200||q.getY() < -100||q.getY()>jogo.getHeight()+300)continue;
            if(c.predio()!=null){
                int cor=Arrays.hashCode(c.predio().base());
                Color parede=paredePorTipo(c.predio().tipo(),cor);
                Color telhado=telhadoPorTipo(c.predio().tipo(),cor);
                double altura=Math.max(13,c.predio().altura());
                if ("hospital".equals(c.predio().tipo()) || "universidade".equals(c.predio().tipo())
                        || "shopping".equals(c.predio().tipo()) || "aeroporto".equals(c.predio().tipo()))
                    altura=Math.max(18,altura);
                desenharPredioVoxel(jogo,g,c.predio(),altura,parede,telhado);
                desenharIdentificacao(g,jogo,c.predio(),altura);
            }else{
                desenharArvoreVoxel(jogo,g,c.arvore());
            }
        }
        for(LinhaPropria.Linha l:jogo.s.linhas)for(LinhaPropria.Onibus b:l.onibus){
            LinhaPropria.Pt c=SimulationEngine.em(l.rota,b.d);double cos=Math.cos(b.rumo),sen=Math.sin(b.rumo);
            LinhaPropria.Pt[] base=new LinhaPropria.Pt[4];double[][] q={{-16,-7},{16,-7},{16,7},{-16,7}};
            for(int k=0;k<4;k++)base[k]=new LinhaPropria.Pt(c.x()+q[k][0]*cos-q[k][1]*sen,c.y()+q[k][0]*sen+q[k][1]*cos);
            desenharOnibusVoxel(jogo,g,base,l.cor);
        }
        LinhaPropria.Bloco sobre=jogo.mouse==null?null:LinhaPropria.bloco(jogo.mundo(jogo.mouse));
        Area escuro=new Area(new Rectangle(jogo.getWidth(),jogo.getHeight()));
        jogo.s.blocos.forEach(b->escuro.subtract(new Area(quadrado(jogo,b))));
        if(sobre!=null&&!jogo.s.blocos.contains(sobre)){
            escuro.subtract(new Area(quadrado(jogo,sobre)));g.setColor(new Color(11,18,32,50));g.fill(quadrado(jogo,sobre));
        }
        g.setColor(new Color(11,18,32,125));g.fill(escuro);
        if(sobre!=null){g.setColor(new Color(0xffd83a));g.setStroke(new BasicStroke(6));g.draw(quadrado(jogo,sobre));}
        for(LinhaPropria.Parada p:jogo.s.paradas){
            Point2D q=tela(jogo,p.p,0);
            g.setColor(RenderAssets.CONTORNO);
            g.fillRect((int)q.getX()-2,(int)q.getY()-24,4,24);
            boolean escolhida=jogo.rascunho!=null&&jogo.rascunho.paradas.contains(p);
            Color placa=escolhida?new Color(0x1769aa):new Color(0x1677c8);
            RenderAssets.face(g,new Rectangle2D.Double(q.getX()-10,q.getY()-38,20,17),placa);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial",Font.BOLD,13));
            g.drawString("P",(int)q.getX()-4,(int)q.getY()-25);
            desenharIndicadorFila(g,jogo,p,q);
        }
    }

    /*
     * Construções em voxels: cada edifício é convertido em colunas de cubos
     * alinhadas à malha do mundo. A projeção continua isométrica e não altera
     * os dados geográficos nem a lógica de simulação.
     */
    private record ColunaVoxel(double x, double y, int altura) {}

    private static void desenharPredioVoxel(LinhaPropria jogo, Graphics2D g,
            LinhaPropria.Predio predio, double altura, Color parede, Color telhado) {
        LinhaPropria.Pt[] base = predio.base();
        Path2D contorno = new Path2D.Double();
        for (int i=0;i<base.length;i++) {
            if(i==0)contorno.moveTo(base[i].x(),base[i].y());
            else contorno.lineTo(base[i].x(),base[i].y());
        }
        contorno.closePath();

        final double lado=12.0;
        double minX=Double.POSITIVE_INFINITY,minY=Double.POSITIVE_INFINITY;
        double maxX=Double.NEGATIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;
        for(LinhaPropria.Pt p:base){
            minX=Math.min(minX,p.x());maxX=Math.max(maxX,p.x());
            minY=Math.min(minY,p.y());maxY=Math.max(maxY,p.y());
        }
        java.util.List<ColunaVoxel> colunas=new ArrayList<>();
        for(double x=Math.floor(minX/lado)*lado;x<maxX;x+=lado){
            for(double y=Math.floor(minY/lado)*lado;y<maxY;y+=lado){
                if(contorno.contains(x+lado/2,y+lado/2)){
                    colunas.add(new ColunaVoxel(x,y,
                            Math.max(1,(int)Math.ceil(altura/7.5))));
                }
            }
        }
        colunas.sort(Comparator.comparingDouble(c->c.x()+c.y()));
        for(ColunaVoxel coluna:colunas){
            for(int z=0;z<coluna.altura();z++){
                Color variacao=(z==coluna.altura()-1)?telhado:
                        (Math.floorMod((int)(coluna.x()*3+coluna.y()*7+z),5)==0
                                ?parede.brighter():parede);
                desenharCuboVoxel(jogo,g,coluna.x(),coluna.y(),lado,z*7.5,7.5,variacao);
            }
        }
    }

    private static void desenharCuboVoxel(LinhaPropria jogo,Graphics2D g,
            double x,double y,double lado,double base,double altura,Color cor){
        Point2D a=tela(jogo,new LinhaPropria.Pt(x,y),base+altura);
        Point2D b=tela(jogo,new LinhaPropria.Pt(x+lado,y),base+altura);
        Point2D c=tela(jogo,new LinhaPropria.Pt(x+lado,y+lado),base+altura);
        Point2D d=tela(jogo,new LinhaPropria.Pt(x,y+lado),base+altura);
        Point2D bb=tela(jogo,new LinhaPropria.Pt(x+lado,y),base);
        Point2D cc=tela(jogo,new LinhaPropria.Pt(x+lado,y+lado),base);
        Point2D dd=tela(jogo,new LinhaPropria.Pt(x,y+lado),base);

        Path2D faceDireita=new Path2D.Double();
        faceDireita.moveTo(b.getX(),b.getY());faceDireita.lineTo(c.getX(),c.getY());
        faceDireita.lineTo(cc.getX(),cc.getY());faceDireita.lineTo(bb.getX(),bb.getY());faceDireita.closePath();
        Path2D faceEsquerda=new Path2D.Double();
        faceEsquerda.moveTo(d.getX(),d.getY());faceEsquerda.lineTo(c.getX(),c.getY());
        faceEsquerda.lineTo(cc.getX(),cc.getY());faceEsquerda.lineTo(dd.getX(),dd.getY());faceEsquerda.closePath();
        Path2D topo=new Path2D.Double();
        topo.moveTo(a.getX(),a.getY());topo.lineTo(b.getX(),b.getY());
        topo.lineTo(c.getX(),c.getY());topo.lineTo(d.getX(),d.getY());topo.closePath();

        g.setColor(cor.darker().darker());g.fill(faceDireita);
        g.setColor(cor.darker());g.fill(faceEsquerda);
        g.setColor(cor);g.fill(topo);
        if(jogo.camera.getZoom()>=0.65){
            g.setStroke(new BasicStroke(0.7f));
            g.setColor(new Color(25,30,32,75));
            g.draw(faceDireita);g.draw(faceEsquerda);g.draw(topo);
        }
    }

    private static void desenharArvoreVoxel(LinhaPropria jogo,Graphics2D g,LinhaPropria.Pt p){
        double zoom=jogo.camera.getZoom();
        double tronco=5,folha=13;
        desenharCuboVoxel(jogo,g,p.x()-tronco/2,p.y()-tronco/2,tronco,0,13,new Color(0x76502d));
        desenharCuboVoxel(jogo,g,p.x()-folha/2,p.y()-folha/2,folha,12,13,new Color(0x397b32));
        desenharCuboVoxel(jogo,g,p.x()-folha/2+3,p.y()-folha/2+2,folha*.72,25,10,new Color(0x579b3d));
        desenharCuboVoxel(jogo,g,p.x()-folha/2+5,p.y()-folha/2+4,folha*.42,35,7,new Color(0x79b94d));
    }

    private static void desenharOnibusVoxel(LinhaPropria jogo,Graphics2D g,
            LinhaPropria.Pt[] base,Color cor){
        // Carroceria com faces facetadas e janelas em blocos, mantendo a orientação da rota.
        solido(jogo,g,base,2,14,cor.darker(),cor.brighter(),false);
        for(int i=0;i<base.length;i++){
            LinhaPropria.Pt a=base[i],b=base[(i+1)%base.length];
            double comprimento=a.dist(b);
            int pecas=Math.max(1,(int)(comprimento/7));
            for(int k=1;k<pecas;k++){
                double t=(double)k/pecas;
                LinhaPropria.Pt p=new LinhaPropria.Pt(a.x()+(b.x()-a.x())*t,
                        a.y()+(b.y()-a.y())*t);
                Point2D q=tela(jogo,p,9);
                g.setColor(new Color(0x8bc8d8));
                g.fillRect((int)q.getX()-2,(int)q.getY()-3,4,4);
            }
        }
    }

    private static Color paredePorTipo(String tipo,int semente) {
        if ("hospital".equals(tipo)) return new Color(0xe8e9e5);
        if ("escola".equals(tipo)) return new Color(0xe2c77e);
        if ("universidade".equals(tipo)) return new Color(0xd8d0b8);
        if ("shopping".equals(tipo)) return new Color(0xb8c5c9);
        if ("aeroporto".equals(tipo)) return new Color(0xb8c4c8);
        if ("farmacia".equals(tipo)) return new Color(0xe5e2d7);
        return RenderAssets.PAREDES[Math.floorMod(semente,RenderAssets.PAREDES.length)];
    }

    private static Color telhadoPorTipo(String tipo,int semente) {
        if ("hospital".equals(tipo)) return new Color(0x9caeb5);
        if ("escola".equals(tipo)) return new Color(0xc58a35);
        if ("universidade".equals(tipo)) return new Color(0x8b6042);
        if ("shopping".equals(tipo)) return new Color(0x657f91);
        if ("aeroporto".equals(tipo)) return new Color(0x87969b);
        if ("farmacia".equals(tipo)) return new Color(0x3d8b78);
        return RenderAssets.TELHADOS[Math.floorMod(semente,RenderAssets.TELHADOS.length)];
    }

    private static void desenharIdentificacao(Graphics2D g,LinhaPropria jogo,
            LinhaPropria.Predio predio,double altura) {
        String nome=predio.nome();
        if (nome==null || nome.isBlank() || jogo.camera.getZoom()<0.85) return;
        LinhaPropria.Pt centro=centro(predio.base());
        Point2D p=tela(jogo,centro,altura+2);
        g.setFont(new Font("Arial",Font.BOLD,Math.max(9,(int)(10*jogo.camera.getZoom()))));
        FontMetrics fm=g.getFontMetrics();
        int largura=fm.stringWidth(nome)+8;
        g.setColor(new Color(25,35,42,190));
        g.fillRoundRect((int)p.getX()-largura/2,(int)p.getY()-fm.getAscent()-4,
                largura,fm.getHeight()+4,6,6);
        g.setColor(Color.WHITE);
        g.drawString(nome,(int)p.getX()-fm.stringWidth(nome)/2,(int)p.getY());
    }

    private static LinhaPropria.Pt centro(LinhaPropria.Pt[] base) {
        double x=0,y=0;
        for(LinhaPropria.Pt p:base){x+=p.x();y+=p.y();}
        return new LinhaPropria.Pt(x/base.length,y/base.length);
    }

    private static void desenharIndicadorFila(Graphics2D g,LinhaPropria jogo,
            LinhaPropria.Parada parada,Point2D q) {
        double capacidade=60.0;
        double ocupacao=Math.max(0,Math.min(1,parada.fila/capacidade));
        int largura=Math.max(13,(int)(25*Math.max(0.7,jogo.camera.getZoom())));
        int altura=Math.max(3,(int)(5*Math.max(0.7,jogo.camera.getZoom())));
        int x=(int)q.getX()-largura/2;
        int y=(int)q.getY()+3;

        g.setColor(new Color(0x263238));
        g.fillRoundRect(x-1,y-1,largura+2,altura+2,3,3);
        g.setColor(new Color(0xd7dedb));
        g.fillRoundRect(x,y,largura,altura,2,2);
        if(ocupacao<=0)return;

        // Verde com pouca fila, amarelo no meio e vermelho quando a parada enche.
        float hue=(float)(0.33*(1.0-ocupacao));
        g.setColor(Color.getHSBColor(hue,0.88f,0.88f));
        int preenchido=Math.max(1,(int)Math.round(largura*ocupacao));
        g.fillRoundRect(x,y,preenchido,altura,2,2);
    }

    private static boolean ruaVisivel(LinhaPropria jogo, LinhaPropria.Pt[] rua) {
        double minX=Double.POSITIVE_INFINITY,minY=Double.POSITIVE_INFINITY;
        double maxX=Double.NEGATIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;
        for(LinhaPropria.Pt ponto:rua){
            Point2D p=tela(jogo,ponto,0);
            minX=Math.min(minX,p.getX()); maxX=Math.max(maxX,p.getX());
            minY=Math.min(minY,p.getY()); maxY=Math.max(maxY,p.getY());
        }
        return maxX>=-80 && minX<=jogo.getWidth()+80
                && maxY>=-80 && minY<=jogo.getHeight()+80;
    }

    private static <E> java.util.List<E> juntar(java.util.List<E> a,java.util.List<E> b){java.util.List<E> r=new ArrayList<>(a);r.addAll(b);return r;}

}
