import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;

/**
 * Renderizador voxel 3D por software.
 *
 * A geometria existe em coordenadas tridimensionais (x, y, altura), é
 * projetada por uma câmera ortográfica isométrica e rasterizada com z-buffer.
 * Não depende de bibliotecas externas nem altera o formato do salvamento.
 */
final class Voxel3DRenderer {
    private record V3(double x, double y, double z) {}
    private record Projetado(double x, double y, double profundidade) {}

    private static final double TAMANHO_VOXEL = 12.0;
    private static final double ALTURA_VOXEL = 8.0;
    private static BufferedImage quadroCache;
    private static int[] pixelsCache;
    private static double[] profundidadeCache;

    private Voxel3DRenderer() {}

    static void desenhar(Graphics2D destino, LinhaPropria jogo) {
        int largura = Math.max(1, jogo.getWidth());
        int altura = Math.max(1, jogo.getHeight());
        if(quadroCache==null||quadroCache.getWidth()!=largura||quadroCache.getHeight()!=altura){
            quadroCache=new BufferedImage(largura,altura,BufferedImage.TYPE_INT_ARGB);
            pixelsCache=((java.awt.image.DataBufferInt)quadroCache.getRaster().getDataBuffer()).getData();
            profundidadeCache=new double[largura*altura];
        }
        BufferedImage quadro=quadroCache;
        int[] pixels=pixelsCache;
        double[] profundidade=profundidadeCache;
        Arrays.fill(pixels,0);
        Arrays.fill(profundidade,Double.NEGATIVE_INFINITY);

        Rasterizador r = new Rasterizador(jogo, largura, altura, pixels, profundidade);

        desenharMalhaViaria(r,jogo);

        for (WorldSceneBuilder.Cena cena : jogo.cena()) {
            if (cena.predio() != null) {
                desenharPredio(r, cena.predio());
            } else if (cena.arvore() != null) {
                desenharArvore(r, cena.arvore());
            }
        }

        for (LinhaPropria.Linha linha : jogo.s.linhas) {
            for (LinhaPropria.Onibus onibus : linha.onibus) {
                LinhaPropria.Pt centro = SimulationEngine.em(linha.rota, onibus.d);
                double c = Math.cos(onibus.rumo), s = Math.sin(onibus.rumo);
                double[][] cantos = {{-17,-7},{17,-7},{17,7},{-17,7}};
                LinhaPropria.Pt[] base = new LinhaPropria.Pt[4];
                for (int i=0;i<4;i++) {
                    double x=cantos[i][0], y=cantos[i][1];
                    base[i]=new LinhaPropria.Pt(centro.x()+x*c-y*s,centro.y()+x*s+y*c);
                }
                desenharPrisma(r,base,2,17,linha.cor);
                desenharJanelasOnibus(r,base);
            }
        }

        destino.drawImage(quadro, 0, 0, null);
    }

    private static void desenharMalhaViaria(Rasterizador r,LinhaPropria jogo) {
        java.util.List<LinhaPropria.Pt[]> ruas=new ArrayList<>();
        Set<String> geometriasVistas=new HashSet<>();
        for (LinhaPropria.Pt[] rua : jogo.s.ruas) {
            if (geometriasVistas.add(chaveRua(rua))) ruas.add(rua);
        }
        for (LinhaPropria.Pt[] rua : jogo.previa.ruas) {
            if (geometriasVistas.add(chaveRua(rua))) ruas.add(rua);
        }
        // Conta quantas vias compartilham cada nó. O acabamento circular é
        // aplicado somente em cruzamentos reais, nunca em cada ponto intermediário
        // da geometria OSM (o que criava uma sequência de "bolhas" nas ruas).
        Map<LinhaPropria.Pt,Integer> ocorrencias = new HashMap<>();
        for (LinhaPropria.Pt[] rua : ruas) {
            for (LinhaPropria.Pt ponto : rua) ocorrencias.merge(ponto, 1, Integer::sum);
        }
        for(LinhaPropria.Pt[] rua:ruas){
            for(int i=1;i<rua.length;i++){
                LinhaPropria.Pt a=rua[i-1],b=rua[i];
                double dx=b.x()-a.x(),dy=b.y()-a.y();
                double comprimento=Math.hypot(dx,dy);
                if(comprimento<0.01)continue;
                double nx=-dy/comprimento,ny=dx/comprimento;
                // Calçadas e asfalto formam uma única seção contínua da rua.
                desenharFaixa(r,a,b,nx,ny,7.5,13.5,0.8,new Color(0xbebdb5));
                desenharFaixa(r,a,b,nx,ny,-13.5,-7.5,0.8,new Color(0xbebdb5));
                desenharFaixa(r,a,b,nx,ny,-7.5,7.5,1.4,new Color(0x4b4d52));
            }
        }
        for (Map.Entry<LinhaPropria.Pt,Integer> no : ocorrencias.entrySet()) {
            if (no.getValue() >= 2) desenharEncontroVia(r, no.getKey());
        }
    }

    private static String chaveRua(LinhaPropria.Pt[] rua) {
        StringBuilder direta = new StringBuilder();
        StringBuilder inversa = new StringBuilder();
        for (LinhaPropria.Pt ponto : rua) {
            String coordenada = Long.toHexString(Double.doubleToLongBits(ponto.x()))
                    + ":" + Long.toHexString(Double.doubleToLongBits(ponto.y())) + ";";
            direta.append(coordenada);
        }
        for (int i = rua.length - 1; i >= 0; i--) {
            LinhaPropria.Pt ponto = rua[i];
            inversa.append(Long.toHexString(Double.doubleToLongBits(ponto.x())))
                    .append(":")
                    .append(Long.toHexString(Double.doubleToLongBits(ponto.y())))
                    .append(";");
        }
        String a = direta.toString(), b = inversa.toString();
        return a.compareTo(b) <= 0 ? a : b;
    }

    private static void desenharEncontroVia(Rasterizador r, LinhaPropria.Pt centro) {
        final int lados = 16;
        Projetado[] externo = new Projetado[lados];
        Projetado[] interno = new Projetado[lados];
        Projetado centroPista = r.projetar(new V3(centro.x(), centro.y(), 1.4));
        for (int i = 0; i < lados; i++) {
            double angulo = Math.PI * 2 * i / lados;
            double cos = Math.cos(angulo), sin = Math.sin(angulo);
            externo[i] = r.projetar(new V3(centro.x()+cos*13.5, centro.y()+sin*13.5, 0.8));
            interno[i] = r.projetar(new V3(centro.x()+cos*7.5, centro.y()+sin*7.5, 1.4));
        }
        for (int i = 0; i < lados; i++) {
            int prox = (i+1)%lados;
            r.triangulo(externo[i], externo[prox], interno[prox], new Color(0xbebdb5));
            r.triangulo(externo[i], interno[prox], interno[i], new Color(0xbebdb5));
            r.triangulo(centroPista, interno[i], interno[prox], new Color(0x4b4d52));
        }
    }

    private static void desenharFaixa(Rasterizador r,LinhaPropria.Pt a,LinhaPropria.Pt b,
            double nx,double ny,double de,double ate,double espessura,Color cor){
        double minX=Math.min(a.x(),b.x())-Math.abs(nx*ate)-4;
        double maxX=Math.max(a.x(),b.x())+Math.abs(nx*ate)+4;
        double minY=Math.min(a.y(),b.y())-Math.abs(ny*ate)-4;
        double maxY=Math.max(a.y(),b.y())+Math.abs(ny*ate)+4;
        if(!r.visivel(minX,minY,maxX,maxY,espessura+2))return;
        LinhaPropria.Pt[] faixa={
            new LinhaPropria.Pt(a.x()+nx*de,a.y()+ny*de),
            new LinhaPropria.Pt(b.x()+nx*de,b.y()+ny*de),
            new LinhaPropria.Pt(b.x()+nx*ate,b.y()+ny*ate),
            new LinhaPropria.Pt(a.x()+nx*ate,a.y()+ny*ate)
        };
        desenharPrisma(r,faixa,0,espessura,cor);
    }

    private static void desenharPredio(Rasterizador r, LinhaPropria.Predio predio) {
        LinhaPropria.Pt[] base = predio.base();
        if (base == null || base.length < 3) return;
        Path2D poligono = new Path2D.Double();
        for (int i=0;i<base.length;i++) {
            if(i==0)poligono.moveTo(base[i].x(),base[i].y());
            else poligono.lineTo(base[i].x(),base[i].y());
        }
        poligono.closePath();

        double minX=Double.POSITIVE_INFINITY,minY=Double.POSITIVE_INFINITY;
        double maxX=Double.NEGATIVE_INFINITY,maxY=Double.NEGATIVE_INFINITY;
        for(LinhaPropria.Pt p:base){
            minX=Math.min(minX,p.x()); maxX=Math.max(maxX,p.x());
            minY=Math.min(minY,p.y()); maxY=Math.max(maxY,p.y());
        }
        if (!r.visivel(minX,minY,maxX,maxY,predio.altura()+20)) return;

        int niveis=Math.max(1,(int)Math.ceil(Math.max(8,predio.altura())/ALTURA_VOXEL));
        Color parede=corParede(predio.tipo(),Arrays.hashCode(base));
        Color teto=corTeto(predio.tipo(),Arrays.hashCode(base));
        for(double x=Math.floor(minX/TAMANHO_VOXEL)*TAMANHO_VOXEL;x<maxX;x+=TAMANHO_VOXEL){
            for(double y=Math.floor(minY/TAMANHO_VOXEL)*TAMANHO_VOXEL;y<maxY;y+=TAMANHO_VOXEL){
                if(!poligono.contains(x+TAMANHO_VOXEL/2,y+TAMANHO_VOXEL/2))continue;
                for(int z=0;z<niveis;z++){
                    Color cor=z==niveis-1?teto:parede;
                    if(Math.floorMod((int)(x*3+y*7+z),7)==0)cor=cor.brighter();
                    r.cubo(x,y,z*ALTURA_VOXEL,TAMANHO_VOXEL,ALTURA_VOXEL,cor);
                }
            }
        }
    }

    private static void desenharArvore(Rasterizador r,LinhaPropria.Pt p) {
        if(!r.visivel(p.x()-20,p.y()-20,p.x()+20,p.y()+20,55))return;
        r.cubo(p.x()-2.5,p.y()-2.5,0,5,15,new Color(0x76502d));
        r.cubo(p.x()-8,p.y()-8,13,16,14,new Color(0x286b32));
        r.cubo(p.x()-7,p.y()-7,25,14,13,new Color(0x39843b));
        r.cubo(p.x()-5,p.y()-5,36,10,9,new Color(0x66a94a));
    }

    private static void desenharPrisma(Rasterizador r,LinhaPropria.Pt[] base,
            double zBase,double altura,Color cor) {
        Projetado[] baixo=new Projetado[4],alto=new Projetado[4];
        for(int i=0;i<4;i++){
            baixo[i]=r.projetar(new V3(base[i].x(),base[i].y(),zBase));
            alto[i]=r.projetar(new V3(base[i].x(),base[i].y(),zBase+altura));
        }
        Color lateralA=cor.darker(),lateralB=cor.darker().darker(),topo=cor.brighter();
        r.quadrilatero(alto[0],alto[1],alto[2],alto[3],topo);
        r.quadrilatero(baixo[0],baixo[1],alto[1],alto[0],lateralA);
        r.quadrilatero(baixo[1],baixo[2],alto[2],alto[1],lateralB);
        r.quadrilatero(baixo[2],baixo[3],alto[3],alto[2],lateralA);
        r.quadrilatero(baixo[3],baixo[0],alto[0],alto[3],lateralB);
    }

    private static void desenharJanelasOnibus(Rasterizador r,LinhaPropria.Pt[] base) {
        // Janelas são pequenos painéis 3D elevados nas laterais do veículo.
        for(int lado=0;lado<4;lado++){
            LinhaPropria.Pt a=base[lado],b=base[(lado+1)%4];
            int n=Math.max(1,(int)(a.dist(b)/8));
            for(int i=1;i<n;i++){
                double t=(double)i/n;
                double x=a.x()+(b.x()-a.x())*t;
                double y=a.y()+(b.y()-a.y())*t;
                double dx=(b.x()-a.x())/n,dy=(b.y()-a.y())/n;
                // Painéis discretos desenhados como cubos de vidro na carroceria.
                r.cubo(x-1.4,y-1.4,9,2.8,4,new Color(0x75b9cf));
            }
        }
    }

    private static Color corParede(String tipo,int seed) {
        return switch(tipo==null?"":tipo){
            case "hospital" -> new Color(0xe5e8e4);
            case "escola" -> new Color(0xe0c17b);
            case "universidade" -> new Color(0xd4cbb4);
            case "shopping" -> new Color(0xb5c4ca);
            case "aeroporto" -> new Color(0xb8c5c9);
            case "farmacia" -> new Color(0xdce4d8);
            default -> RenderAssets.PAREDES[Math.floorMod(seed,RenderAssets.PAREDES.length)];
        };
    }

    private static Color corTeto(String tipo,int seed) {
        return switch(tipo==null?"":tipo){
            case "hospital" -> new Color(0x9aadb5);
            case "escola" -> new Color(0xc48b3c);
            case "universidade" -> new Color(0x805c45);
            case "shopping" -> new Color(0x657f91);
            case "aeroporto" -> new Color(0x87969b);
            case "farmacia" -> new Color(0x438b78);
            default -> RenderAssets.TELHADOS[Math.floorMod(seed,RenderAssets.TELHADOS.length)];
        };
    }

    private static final class Rasterizador {
        final LinhaPropria jogo;
        final int largura,altura;
        final int[] pixels;
        final double[] zBuffer;
        final double zoom,cx,cy;
        final double kx,ky;

        Rasterizador(LinhaPropria jogo,int largura,int altura,int[] pixels,double[] zBuffer){
            this.jogo=jogo;this.largura=largura;this.altura=altura;
            this.pixels=pixels;this.zBuffer=zBuffer;
            zoom=jogo.camera.getZoom();cx=jogo.s.camX;cy=jogo.s.camY;
            kx=zoom*0.707;ky=zoom*0.707;
        }

        Projetado projetar(V3 p){
            double dx=p.x()-cx,dy=p.y()-cy;
            double sx=largura/2.0+(dx-dy)*kx;
            double sy=altura/2.0-(dx+dy)*ky*0.5-p.z()*zoom*0.8;
            // Câmera ortográfica: profundidade real da geometria controla a oclusão.
            double z=(dx+dy)*0.577+p.z()*0.577;
            return new Projetado(sx,sy,z);
        }

        void cubo(double x,double y,double z,double lado,double alturaCubo,Color cor){
            V3 a=new V3(x,y,z),b=new V3(x+lado,y,z),c=new V3(x+lado,y+lado,z),d=new V3(x,y+lado,z);
            V3 e=new V3(x,y,z+alturaCubo),f=new V3(x+lado,y,z+alturaCubo);
            V3 g=new V3(x+lado,y+lado,z+alturaCubo),h=new V3(x,y+lado,z+alturaCubo);
            Projetado pa=projetar(a),pb=projetar(b),pc=projetar(c),pd=projetar(d);
            Projetado pe=projetar(e),pf=projetar(f),pg=projetar(g),ph=projetar(h);
            quadrilatero(pe,pf,pg,ph,cor.brighter());
            quadrilatero(pa,pb,pf,pe,cor.darker());
            quadrilatero(pb,pc,pg,pf,cor.darker().darker());
            quadrilatero(pc,pd,ph,pg,cor.darker());
            quadrilatero(pd,pa,pe,ph,cor.darker().darker());
        }

        void quadrilatero(Projetado a,Projetado b,Projetado c,Projetado d,Color cor){
            triangulo(a,b,c,cor);triangulo(a,c,d,cor);
        }

        void triangulo(Projetado a,Projetado b,Projetado c,Color cor){
            double area=(b.x()-a.x())*(c.y()-a.y())-(b.y()-a.y())*(c.x()-a.x());
            if(Math.abs(area)<0.0001)return;
            int minX=Math.max(0,(int)Math.floor(Math.min(a.x(),Math.min(b.x(),c.x()))));
            int maxX=Math.min(largura-1,(int)Math.ceil(Math.max(a.x(),Math.max(b.x(),c.x()))));
            int minY=Math.max(0,(int)Math.floor(Math.min(a.y(),Math.min(b.y(),c.y()))));
            int maxY=Math.min(altura-1,(int)Math.ceil(Math.max(a.y(),Math.max(b.y(),c.y()))));
            if(minX>maxX||minY>maxY)return;
            int rgb=cor.getRGB();
            for(int y=minY;y<=maxY;y++){
                double py=y+0.5;
                for(int x=minX;x<=maxX;x++){
                    double px=x+0.5;
                    double w0=((b.x()-px)*(c.y()-py)-(b.y()-py)*(c.x()-px))/area;
                    double w1=((c.x()-px)*(a.y()-py)-(c.y()-py)*(a.x()-px))/area;
                    double w2=1-w0-w1;
                    if(w0>=-1e-8&&w1>=-1e-8&&w2>=-1e-8){
                        double z=w0*a.profundidade()+w1*b.profundidade()+w2*c.profundidade();
                        int indice=y*largura+x;
                        if(z>zBuffer[indice]){
                            zBuffer[indice]=z;pixels[indice]=rgb;
                        }
                    }
                }
            }
        }

        boolean visivel(double minX,double minY,double maxX,double maxY,double alturaObjeto){
            Projetado[] p={
                projetar(new V3(minX,minY,0)),projetar(new V3(maxX,minY,0)),
                projetar(new V3(maxX,maxY,alturaObjeto)),projetar(new V3(minX,maxY,alturaObjeto))
            };
            double x0=Double.POSITIVE_INFINITY,y0=Double.POSITIVE_INFINITY;
            double x1=Double.NEGATIVE_INFINITY,y1=Double.NEGATIVE_INFINITY;
            for(Projetado q:p){x0=Math.min(x0,q.x());x1=Math.max(x1,q.x());y0=Math.min(y0,q.y());y1=Math.max(y1,q.y());}
            return x1>=-80&&x0<=largura+80&&y1>=-100&&y0<=altura+100;
        }
    }
}
