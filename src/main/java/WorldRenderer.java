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
        // Calçadas contínuas, recortadas para não invadir os lotes dos edifícios.
        float larguraCalcada=(float)(via+34*jogo.camera.getZoom());
        float larguraMeioFio=(float)(via+18*jogo.camera.getZoom());
        BasicStroke contornoCalcada=new BasicStroke(larguraCalcada,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND);
        BasicStroke contornoInterno=new BasicStroke(larguraMeioFio,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND);
        Area calcadas=new Area();
        for(LinhaPropria.Pt[] rua:ruas)
            calcadas.add(new Area(contornoCalcada.createStrokedShape(forma(jogo,0,rua))));
        Area faixaInterna=new Area();
        for(LinhaPropria.Pt[] rua:ruas)
            faixaInterna.add(new Area(contornoInterno.createStrokedShape(forma(jogo,0,rua))));
        calcadas.subtract(faixaInterna);
        // Remove a projeção da base dos prédios da calçada; assim ela termina
        // junto às fachadas em vez de aparecer por baixo das construções.
        for(LinhaPropria.Predio predio:jogo.s.predios)
            calcadas.subtract(new Area(forma(jogo,0,predio.base())));
        for(LinhaPropria.Predio predio:jogo.previa.predios)
            calcadas.subtract(new Area(forma(jogo,0,predio.base())));
        g.setColor(new Color(0xbebdb5));
        g.fill(calcadas);
        // Meio-fio delimitando a pista.
        g.setStroke(contornoInterno);
        g.setColor(new Color(0x777773));
        for(LinhaPropria.Pt[] rua:ruas)g.draw(forma(jogo,0,rua));
        // Asfalto.
        g.setStroke(new BasicStroke(via,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x55555c));
        for(LinhaPropria.Pt[] rua:ruas)g.draw(forma(jogo,0,rua));
        g.setStroke(new BasicStroke(4));
        for(LinhaPropria.Linha l:jogo.s.linhas){g.setColor(l.cor);g.draw(forma(jogo,0,l.rota.toArray(LinhaPropria.Pt[]::new)));}
        for(WorldSceneBuilder.Cena c:jogo.cena()){
            Point2D q=tela(jogo,c.predio()!=null?c.predio().base()[0]:c.arvore(),0);
            if(q.getX() < -200||q.getX()>jogo.getWidth()+200||q.getY() < -100||q.getY()>jogo.getHeight()+300)continue;
            if(c.predio()!=null){
                int cor=Math.abs(Arrays.hashCode(c.predio().base()));
                solido(jogo,g,c.predio().base(),0,Math.max(13,c.predio().altura()),RenderAssets.PAREDES[cor%RenderAssets.PAREDES.length],RenderAssets.TELHADOS[cor%RenderAssets.TELHADOS.length],c.detalhe());
            }else{
                double r=Math.max(5,7*jogo.camera.getZoom()),x=q.getX(),y=q.getY();
                g.setColor(new Color(0x5b3a1e));g.fill(new Rectangle2D.Double(x-2,y-r,4,r));
                g.setColor(new Color(0x1f4a17));g.fill(new Ellipse2D.Double(x-r,y-r*2.6,r*2,r*2));
                g.setColor(new Color(0x34751f));g.fill(new Ellipse2D.Double(x-r*.85,y-r*2.55,r*1.6,r*1.6));
                g.setColor(new Color(0x6fb33f));g.fill(new Ellipse2D.Double(x-r*.6,y-r*2.4,r,r*.8));
            }
        }
        for(LinhaPropria.Linha l:jogo.s.linhas)for(LinhaPropria.Onibus b:l.onibus){
            LinhaPropria.Pt c=SimulationEngine.em(l.rota,b.d);double cos=Math.cos(b.rumo),sen=Math.sin(b.rumo);
            LinhaPropria.Pt[] base=new LinhaPropria.Pt[4];double[][] q={{-16,-7},{16,-7},{16,7},{-16,7}};
            for(int k=0;k<4;k++)base[k]=new LinhaPropria.Pt(c.x()+q[k][0]*cos-q[k][1]*sen,c.y()+q[k][0]*sen+q[k][1]*cos);
            solido(jogo,g,base,2,14,l.cor,l.cor.brighter(),true);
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
            Point2D q=tela(jogo,p.p,0);g.setColor(RenderAssets.CONTORNO);g.fillRect((int)q.getX()-2,(int)q.getY()-24,4,24);
            boolean escolhida=jogo.rascunho!=null&&jogo.rascunho.paradas.contains(p);
            RenderAssets.face(g,new Rectangle2D.Double(q.getX()-9,q.getY()-36,18,15),new Color(escolhida?0xff7a1a:0xffd83a));
        }
    }
    private static <E> java.util.List<E> juntar(java.util.List<E> a,java.util.List<E> b){java.util.List<E> r=new ArrayList<>(a);r.addAll(b);return r;}

}
