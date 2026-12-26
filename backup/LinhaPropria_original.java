import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

public class LinhaPropria extends JPanel {
    static final double T = 1100; // lado do bloco em metros
    static final File SAVE = new File(System.getProperty("user.home"), ".linhapropria.sav");

    record Pt(double x, double y) implements Serializable {
        double dist(Pt o) { return Math.hypot(x - o.x, y - o.y); }
    }
    record Bloco(int i, int j) implements Serializable {}
    record Predio(Pt[] base, double altura) implements Serializable {}
    static class Parada implements Serializable { Pt p; double fila; Parada(Pt p) { this.p = p; } }
    static class Onibus implements Serializable { double d, espera, rumo; int sentido = 1, carga; Parada ultima; }
    static class Linha implements Serializable {
        List<Parada> paradas = new ArrayList<>(); List<Pt> rota = new ArrayList<>(); List<Onibus> onibus = new ArrayList<>(); Color cor;
    }
    static class Estado implements Serializable {
        double lat = -5.089, lon = -42.803, dinheiro = 30000, camX = 550, camY = 550;
        int entregues;
        Set<Bloco> blocos = new HashSet<>();
        Set<Long> vias = new HashSet<>();
        List<Pt[]> ruas = new ArrayList<>();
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
    double zoom = 1.6;
    static final int PIXEL = 3; // tamanho de cada "pixel" do jogo
    Point mouse, arrasto;
    boolean criandoParada, baixando;
    Linha rascunho;
    int velocidade = 1;
    String aviso = "Carregando o seu primeiro lote…";

    LinhaPropria() {
        MouseAdapter m = new MouseAdapter() {
            public void mousePressed(MouseEvent e) { arrasto = e.getPoint(); }
            public void mouseMoved(MouseEvent e) { mouse = e.getPoint(); }
            public void mouseExited(MouseEvent e) { mouse = null; }
            public void mouseDragged(MouseEvent e) {
                if (arrasto == null || arrasto.distance(e.getPoint()) < 5) return;
                Pt de = mundo(arrasto), para = mundo(e.getPoint());
                s.camX += de.x - para.x;
                s.camY += de.y - para.y;
                arrasto = e.getPoint();
                mouse = null;
            }
            public void mouseReleased(MouseEvent e) {
                if (mouse != null || e.getButton() == MouseEvent.BUTTON3) clicar(e.getPoint(), e.getButton() == MouseEvent.BUTTON3);
                mouse = e.getPoint();
                arrasto = null;
            }
            public void mouseWheelMoved(MouseWheelEvent e) { zoom = Math.max(0.12, Math.min(3.5, zoom * Math.pow(0.88, e.getPreciseWheelRotation()))); }
        };
        addMouseListener(m); addMouseMotionListener(m); addMouseWheelListener(m);
        setPreferredSize(new Dimension(1200, 750));
    }

    // projeção isométrica 2:1
    Point2D tela(Pt p, double h) {
        double dx = p.x - s.camX, dy = p.y - s.camY, k = zoom * 0.707;
        return new Point2D.Double(getWidth() / 2.0 + (dx - dy) * k, getHeight() / 2.0 - (dx + dy) * k * 0.5 - h * zoom * 0.8);
    }
    Pt mundo(Point p) {
        double k = zoom * 0.707, u = (p.x - getWidth() / 2.0) / k, v = (getHeight() / 2.0 - p.y) / (k * 0.5);
        return new Pt(s.camX + (u + v) / 2, s.camY + (v - u) / 2);
    }
    static Bloco bloco(Pt p) { return new Bloco((int) Math.floor(p.x / T), (int) Math.floor(p.y / T)); }
    double preco() { return Math.round(5000 * Math.pow(1.4, Math.max(0, s.blocos.size() - 1))); }
    boolean vizinho(Bloco b) { return s.blocos.stream().anyMatch(o -> Math.max(Math.abs(o.i - b.i), Math.abs(o.j - b.j)) == 1); }

    void clicar(Point ponto, boolean direito) {
        Pt w = mundo(ponto);
        Bloco b = bloco(w);
        Parada perto = s.paradas.stream().filter(p -> tela(p.p, 0).distance(ponto) < 12).findFirst().orElse(null);
        if (direito) {
            if (perto != null && rascunho == null) {
                s.paradas.remove(perto);
                s.linhas.removeIf(l -> l.paradas.contains(perto));
            }
        } else if (rascunho != null) {
            if (perto != null && (rascunho.paradas.isEmpty() || rascunho.paradas.get(rascunho.paradas.size() - 1) != perto)) {
                rascunho.paradas.add(perto);
                aviso = rascunho.paradas.size() + " parada(s). Toque em Concluir.";
            }
        } else if (!s.blocos.contains(b)) comprar(b);
        else if (criandoParada) {
            Pt no = maisPerto(w);
            if (no == null || no.dist(w) > 80) aviso = "Clique mais perto de uma rua.";
            else s.paradas.add(new Parada(no));
        }
        repaint();
    }

    void comprar(Bloco b) {
        if (baixando || s.blocos.isEmpty()) return;
        double valor = preco();
        if (!vizinho(b)) { aviso = "Compre antes um bloco vizinho."; return; }
        if (s.dinheiro < valor) { aviso = "Dinheiro insuficiente."; return; }
        if (JOptionPane.showConfirmDialog(this, "Comprar por R$ " + (int) valor + "?", "Bloco", JOptionPane.YES_NO_OPTION) != 0) return;
        Document pronto = baixados.get(b);
        if (pronto != null) { liberar(b, valor, pronto); return; }
        baixando = true;
        aviso = "Baixando ruas e prédios...";
        String caixa = caixa(b);
        new Thread(() -> {
            try {
                Document d = mapa(caixa);
                SwingUtilities.invokeLater(() -> { liberar(b, valor, d); baixando = false; });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> { aviso = "Falha ao baixar o mapa (" + e.getMessage() + "). Tente de novo."; baixando = false; });
            }
        }).start();
    }
    void liberar(Bloco b, double valor, Document d) {
        filtro = b;
        carregar(d);
        filtro = null;
        s.blocos.add(b);
        s.dinheiro -= valor;
        refazerPrevia();
        aviso = "Bloco liberado. Toque em Parada para criar pontos.";
    }

    static byte[] pedir(String url, String corpo) throws Exception {
        HttpRequest.Builder r = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(45)).header("User-Agent", "LinhaPropria/0.3");
        if (corpo != null) r.header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(corpo));
        HttpResponse<byte[]> res = HttpClient.newHttpClient().send(r.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() != 200) throw new IOException("erro " + res.statusCode());
        return res.body();
    }
    static Document ler(byte[] dados) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(dados));
    }
    static Document baixar(String url, String corpo) throws Exception { return ler(pedir(url, corpo)); }

    double lat(double y) { return s.lat + y / 111320; }
    double lon(double x) { return s.lon + x / (111320 * Math.cos(Math.toRadians(s.lat))); }

    static String consulta(String caixa) {
        return "[out:xml][timeout:30];(way[highway~\"^(trunk|primary|secondary|tertiary|residential|unclassified|living_street)$\"]" + caixa + ";way[building]" + caixa + ";);out geom;";
    }
    String caixa(Bloco b) {
        return String.format(Locale.US, "(%.6f,%.6f,%.6f,%.6f)", lat(b.j * T), lon(b.i * T), lat((b.j + 1) * T), lon((b.i + 1) * T));
    }
    static final File CACHE = new File(System.getProperty("user.home"), ".linhapropria-mapas");

    Document mapa(String caixa) throws Exception {
        File arquivo = new File(CACHE, caixa.replaceAll("[()]", "").replace(',', '_') + ".xml");
        if (arquivo.exists()) return ler(java.nio.file.Files.readAllBytes(arquivo.toPath()));
        String corpo = "data=" + URLEncoder.encode(consulta(caixa), StandardCharsets.UTF_8);
        Exception ultimo = null;
        for (String servidor : new String[]{"https://overpass-api.de/api/interpreter", "https://overpass.private.coffee/api/interpreter"}) {
            long inicio = System.currentTimeMillis();
            try {
                byte[] dados = pedir(servidor, corpo);
                Document d = ler(dados);
                // o servidor às vezes responde "ok" com um aviso de erro e sem os dados
                if (d.getElementsByTagName("remark").getLength() > 0) throw new IOException(d.getElementsByTagName("remark").item(0).getTextContent().trim());
                System.out.println("OK " + servidor + " " + dados.length / 1024 + " KB em " + (System.currentTimeMillis() - inicio) / 1000 + " s");
                CACHE.mkdirs();
                java.nio.file.Files.write(arquivo.toPath(), dados);
                return d;
            } catch (Exception e) {
                System.out.println("FALHA " + servidor + " em " + (System.currentTimeMillis() - inicio) / 1000 + " s: " + e);
                ultimo = e;
            }
        }
        throw ultimo;
    }

    // baixa, um por vez, os blocos à venda que estão perto do centro da tela
    void buscarPrevia() {
        if (buscandoPrevia || baixando) return;
        long agora = System.currentTimeMillis();
        if (agora < pausaAte) return;
        boolean primeiro = s.blocos.isEmpty();
        Set<Bloco> faltam = new LinkedHashSet<>();
        if (primeiro) faltam.add(new Bloco(0, 0));
        for (Bloco o : s.blocos)
            for (int i = -1; i <= 1; i++)
                for (int j = -1; j <= 1; j++) {
                    Bloco b = new Bloco(o.i + i, o.j + j);
                    if (!s.blocos.contains(b) && !baixados.containsKey(b)) faltam.add(b);
                }
        if (faltam.isEmpty()) return;
        Pt camera = new Pt(s.camX, s.camY);
        Bloco perto = Collections.min(faltam, Comparator.comparingDouble(b -> new Pt((b.i + 0.5) * T, (b.j + 0.5) * T).dist(camera)));
        List<Bloco> grupo = List.of(perto); // um bloco por pedido
        String caixa = caixa(perto);
        if (primeiro) aviso = "Carregando o seu primeiro lote…";
        buscandoPrevia = true;
        Estado jogo = s;
        double latitude = s.lat, longitude = s.lon;
        new Thread(() -> {
            Document d = null;
            String erro = "";
            try { d = mapa(caixa); } catch (Exception e) { erro = String.valueOf(e.getMessage()); }
            Document doc = d;
            String motivo = erro;
            SwingUtilities.invokeLater(() -> {
                buscandoPrevia = false;
                if (jogo != s || latitude != s.lat || longitude != s.lon) return;
                if (doc == null) {
                    pausaAte = System.currentTimeMillis() + 20000;
                    grupo.forEach(b -> falhas.put(b, System.currentTimeMillis()));
                    aviso = "Mapa não carregou (" + motivo + "). Vou tentar de novo.";
                } else if (primeiro) {
                    liberar(perto, 0, doc); // o primeiro lote é de graça
                    aviso = "Este é o seu primeiro lote. Toque em Parada para começar.";
                } else {
                    grupo.forEach(b -> { if (!s.blocos.contains(b)) baixados.put(b, doc); });
                    carregar(doc, previa);
                    cena = null;
                    if (aviso.startsWith("Mapa não")) aviso = "Mapa carregado.";
                }
            });
        }).start();
    }
    void refazerPrevia() {
        previa = new Estado();
        previa.vias.addAll(s.vias);
        baixados.keySet().removeAll(s.blocos);
        new LinkedHashSet<>(baixados.values()).forEach(d -> carregar(d, previa));
        cena = null;
    }
    void limparPrevia() { baixados.clear(); falhas.clear(); previa = new Estado(); cena = null; }

    Bloco filtro; // quando definido, só entra o que toca este bloco
    void carregar(Document d) { carregar(d, s); }
    void carregar(Document d, Estado alvo) {
        NodeList ws = d.getElementsByTagName("way");
        for (int k = 0; k < ws.getLength(); k++) {
            Element w = (Element) ws.item(k);
            long id = Long.parseLong(w.getAttribute("id"));
            if (alvo.vias.contains(id)) continue;
            NodeList nds = w.getElementsByTagName("nd"), tags = w.getElementsByTagName("tag");
            Pt[] pts = new Pt[nds.getLength()];
            for (int n = 0; n < pts.length; n++) {
                Element nd = (Element) nds.item(n);
                pts[n] = new Pt((Double.parseDouble(nd.getAttribute("lon")) - s.lon) * 111320 * Math.cos(Math.toRadians(s.lat)),
                        (Double.parseDouble(nd.getAttribute("lat")) - s.lat) * 111320);
            }
            if (filtro != null && Arrays.stream(pts).noneMatch(p -> bloco(p).equals(filtro))) continue;
            alvo.vias.add(id);
            Map<String, String> t = new HashMap<>();
            for (int n = 0; n < tags.getLength(); n++) t.put(((Element) tags.item(n)).getAttribute("k"), ((Element) tags.item(n)).getAttribute("v"));
            if (t.containsKey("building")) {
                double h = 6;
                try {
                    if (t.containsKey("height")) h = Double.parseDouble(t.get("height"));
                    else if (t.containsKey("building:levels")) h = 3 * Double.parseDouble(t.get("building:levels"));
                } catch (NumberFormatException ignorado) {}
                alvo.predios.add(new Predio(pts, h));
            } else { alvo.ruas.add(pts); if (alvo == s) ligar(pts); }
        }
            }

    void ligar(Pt[] r) {
        for (int i = 1; i < r.length; i++) {
            grafo.computeIfAbsent(r[i - 1], k -> new ArrayList<>()).add(r[i]);
            grafo.computeIfAbsent(r[i], k -> new ArrayList<>()).add(r[i - 1]);
        }
    }
    Pt maisPerto(Pt p) { return grafo.keySet().stream().min(Comparator.comparingDouble(p::dist)).orElse(null); }

    // menor caminho pelas ruas (Dijkstra)
    List<Pt> caminho(Pt de, Pt para) {
        Map<Pt, Double> dist = new HashMap<>(Map.of(de, 0.0));
        Map<Pt, Pt> veio = new HashMap<>();
        record No(Pt p, double d) {}
        PriorityQueue<No> fila = new PriorityQueue<>(Comparator.comparingDouble(No::d));
        fila.add(new No(de, 0));
        while (!fila.isEmpty()) {
            No n = fila.poll();
            if (n.p.equals(para)) break;
            if (n.d > dist.get(n.p)) continue;
            for (Pt v : grafo.getOrDefault(n.p, List.of())) {
                double nd = n.d + n.p.dist(v);
                if (nd < dist.getOrDefault(v, Double.MAX_VALUE)) { dist.put(v, nd); veio.put(v, n.p); fila.add(new No(v, nd)); }
            }
        }
        if (!dist.containsKey(para)) return null;
        LinkedList<Pt> r = new LinkedList<>();
        for (Pt p = para; p != null; p = veio.get(p)) r.addFirst(p);
        return r;
    }

    void concluirLinha() {
        Linha l = rascunho;
        rascunho = null;
        if (l.paradas.size() < 2) { aviso = "Uma linha precisa de 2 paradas."; return; }
        for (int i = 1; i < l.paradas.size(); i++) {
            List<Pt> trecho = caminho(l.paradas.get(i - 1).p, l.paradas.get(i).p);
            if (trecho == null) { aviso = "Não há rua ligando essas paradas."; return; }
            l.rota.addAll(trecho);
        }
        if (s.dinheiro < 8000) { aviso = "A linha custa R$ 8000."; return; }
        s.dinheiro -= 8000;
        Color[] cores = {new Color(0xd7263d), new Color(0x1b6ef3), new Color(0x12915a), new Color(0x8a3ffc)};
        l.cor = cores[s.linhas.size() % cores.length];
        l.onibus.add(new Onibus());
        s.linhas.add(l);
        aviso = "Linha criada.";
    }

    static double comprimento(List<Pt> r) {
        double t = 0;
        for (int i = 1; i < r.size(); i++) t += r.get(i - 1).dist(r.get(i));
        return t;
    }
    static Pt em(List<Pt> r, double d) {
        for (int i = 1; i < r.size(); i++) {
            Pt a = r.get(i - 1), b = r.get(i);
            double n = a.dist(b);
            if (d <= n && n > 0) { double t = Math.max(0, d) / n; return new Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t); }
            d -= n;
        }
        return r.get(r.size() - 1);
    }

    void passo(double dt) {
        if (dt <= 0) return;
        for (Parada p : s.paradas) {
            if (s.linhas.stream().noneMatch(l -> l.paradas.contains(p))) continue;
            long predios = s.predios.stream().filter(b -> b.base[0].dist(p.p) < 300).count();
            p.fila = Math.min(60, p.fila + (0.5 + Math.min(predios, 300) / 200.0) * dt);
        }
        for (Linha l : s.linhas) {
            double total = comprimento(l.rota);
            for (Onibus o : l.onibus) {
                if (o.espera > 0) o.espera -= dt;
                else {
                    o.d = Math.max(0, Math.min(total, o.d + 60 * dt * o.sentido));
                    s.dinheiro -= 60 * dt * 0.003;
                    Pt aqui = em(l.rota, o.d);
                    for (Parada p : l.paradas)
                        if (p != o.ultima && aqui.dist(p.p) < 20) {
                            int descem = (int) Math.ceil(o.carga * 0.35);
                            int sobem = Math.min((int) p.fila, 40 - o.carga + descem);
                            o.carga += sobem - descem;
                            p.fila -= sobem;
                            s.entregues += descem;
                            s.dinheiro += descem * 27;
                            o.ultima = p;
                            if (sobem + descem > 0) o.espera = Math.min(6, 1 + (sobem + descem) * 0.15);
                            break;
                        }
                    if (o.d >= total) o.sentido = -1;
                    if (o.d <= 0) o.sentido = 1;
                }
                Pt a = em(l.rota, o.d - 14 * o.sentido), c = em(l.rota, o.d + 14 * o.sentido);
                double alvo = Math.atan2(c.y - a.y, c.x - a.x);
                o.rumo += Math.atan2(Math.sin(alvo - o.rumo), Math.cos(alvo - o.rumo)) * Math.min(1, 7 * dt);
            }
        }
    }

    Path2D forma(double h, Pt... pts) {
        Path2D f = new Path2D.Double();
        for (int i = 0; i < pts.length; i++) {
            Point2D q = tela(pts[i], h);
            if (i == 0) f.moveTo(q.getX(), q.getY()); else f.lineTo(q.getX(), q.getY());
        }
        return f;
    }
    Path2D quadrado(Bloco b) {
        Path2D f = forma(0, new Pt(b.i * T, b.j * T), new Pt((b.i + 1) * T, b.j * T), new Pt((b.i + 1) * T, (b.j + 1) * T), new Pt(b.i * T, (b.j + 1) * T));
        f.closePath();
        return f;
    }
    static final Color CONTORNO = new Color(0x2a2118);
    static final Color[] TELHADOS = {new Color(0xb5482f), new Color(0x8a5a33), new Color(0x5d6f8c), new Color(0x3f8a7a), new Color(0xc98a2c)};
    static final Color[] PAREDES = {new Color(0xe3cfa4), new Color(0xd9a67a), new Color(0xcfd3c4), new Color(0xe8e0d0)};
    static final BufferedImage GRAMA = grama();
    static BufferedImage grama() {
        BufferedImage img = new BufferedImage(48, 48, BufferedImage.TYPE_INT_RGB);
        int[] tons = {0x4f8f2f, 0x579a34, 0x4a872c, 0x61a53a};
        Random r = new Random(7);
        for (int x = 0; x < 48; x += 3)
            for (int y = 0; y < 48; y += 3) {
                int cor = tons[r.nextInt(tons.length)];
                for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) img.setRGB(x + a, y + b, cor);
            }
        return img;
    }

    void face(Graphics2D g, Shape f, Color c) {
        g.setColor(c); g.fill(f);
        g.setStroke(new BasicStroke(2)); g.setColor(CONTORNO); g.draw(f);
    }
    void solido(Graphics2D g, Pt[] base, double de, double ate, Color parede, Color topo, boolean janelas) {
        Integer[] ordem = new Integer[base.length];
        for (int i = 0; i < ordem.length; i++) ordem[i] = i;
        // paredes do fundo primeiro
        Arrays.sort(ordem, Comparator.comparingDouble(i -> -(base[i].x + base[i].y + base[(i + 1) % base.length].x + base[(i + 1) % base.length].y)));
        for (int i : ordem) {
            Pt a = base[i], b = base[(i + 1) % base.length];
            Path2D f = forma(de, a, b);
            Point2D p1 = tela(b, ate), p2 = tela(a, ate);
            f.lineTo(p1.getX(), p1.getY()); f.lineTo(p2.getX(), p2.getY()); f.closePath();
            boolean sombra = Math.abs(a.x - b.x) < Math.abs(a.y - b.y);
            face(g, f, sombra ? parede.darker() : parede);
            if (!janelas || zoom < 0.5) continue;
            int n = (int) (a.dist(b) / 9);
            g.setColor(new Color(sombra ? 0x2c4a63 : 0x5d93b8));
            for (double h = de + 3; h + 3 <= ate; h += 6)
                for (int k = 1; k < n; k++) {
                    Point2D q = tela(new Pt(a.x + (b.x - a.x) * k / n, a.y + (b.y - a.y) * k / n), h + 1.5);
                    g.fillRect((int) q.getX() - 1, (int) q.getY() - 2, 4, 5);
                }
        }
        face(g, forma(ate, base), topo);
    }

    record Cena(double fundo, Predio predio, Pt arvore, boolean detalhe) {}
    transient List<Cena> cena;
    transient int cenaVias = -1;
    // prédios e árvores, do fundo para a frente
    List<Cena> cena() {
        if (cena != null && cenaVias == s.vias.size() + previa.vias.size()) return cena;
        cenaVias = s.vias.size() + previa.vias.size();
        cena = new ArrayList<>();
        Set<Bloco> ocupado = new HashSet<>(); // células de 20 m
        for (Pt[] r : juntar(s.ruas, previa.ruas))
            for (int i = 1; i < r.length; i++)
                for (double d = 0; d <= r[i - 1].dist(r[i]); d += 8) marcar(ocupado, em(List.of(r[i - 1], r[i]), d));
        Set<Predio> meus = new HashSet<>(s.predios);
        for (Predio p : juntar(s.predios, previa.predios)) {
            for (Pt q : p.base) marcar(ocupado, q);
            cena.add(new Cena(p.base[0].x + p.base[0].y, p, null, meus.contains(p)));
        }
        Set<Bloco> comMapa = new HashSet<>(s.blocos);
        comMapa.addAll(baixados.keySet());
        for (Bloco b : comMapa) {
            Random r = new Random(b.i * 7919L + b.j);
            for (int n = 0; n < 500; n++) {
                Pt p = new Pt((b.i + r.nextDouble()) * T, (b.j + r.nextDouble()) * T);
                if (!ocupado.contains(new Bloco((int) Math.floor(p.x / 20), (int) Math.floor(p.y / 20)))) cena.add(new Cena(p.x + p.y, null, p, false));
            }
        }
        cena.sort((a, b) -> Double.compare(b.fundo, a.fundo));
        return cena;
    }
    static <E> List<E> juntar(List<E> a, List<E> b) {
        List<E> r = new ArrayList<>(a);
        r.addAll(b);
        return r;
    }
    static void marcar(Set<Bloco> c, Pt p) {
        for (int i = -1; i <= 1; i++)
            for (int j = -1; j <= 1; j++) c.add(new Bloco((int) Math.floor(p.x / 20) + i, (int) Math.floor(p.y / 20) + j));
    }

    void mundoPixelado(Graphics2D g) {
        g.setColor(new Color(0x3f7427));
        g.fillRect(0, 0, getWidth(), getHeight());
        Point2D o = tela(new Pt(0, 0), 0);
        g.setPaint(new TexturePaint(GRAMA, new Rectangle2D.Double(o.getX(), o.getY(), 48, 48)));
        g.fillRect(0, 0, getWidth(), getHeight());
        float via = (float) (13 * zoom);
        for (int camada = 0; camada < 2; camada++) {
            g.setStroke(new BasicStroke(camada == 0 ? via + 5 : via, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(camada == 0 ? 0xbdb6a4 : 0x55555c)); // calçada e asfalto
            for (Pt[] r : juntar(s.ruas, previa.ruas)) g.draw(forma(0, r));
        }
        g.setStroke(new BasicStroke(4));
        for (Linha l : s.linhas) { g.setColor(l.cor); g.draw(forma(0, l.rota.toArray(Pt[]::new))); }

        for (Cena c : cena()) {
            Point2D q = tela(c.predio != null ? c.predio.base[0] : c.arvore, 0);
            if (q.getX() < -200 || q.getX() > getWidth() + 200 || q.getY() < -100 || q.getY() > getHeight() + 300) continue;
            if (c.predio != null) {
                int cor = Math.abs(Arrays.hashCode(c.predio.base));
                solido(g, c.predio.base, 0, Math.max(13, c.predio.altura), PAREDES[cor % PAREDES.length], TELHADOS[cor % TELHADOS.length], c.detalhe);
            } else {
                double r = Math.max(5, 7 * zoom), x = q.getX(), y = q.getY();
                g.setColor(new Color(0x5b3a1e)); g.fill(new Rectangle2D.Double(x - 2, y - r, 4, r));
                g.setColor(new Color(0x1f4a17)); g.fill(new Ellipse2D.Double(x - r, y - r * 2.6, r * 2, r * 2));
                g.setColor(new Color(0x34751f)); g.fill(new Ellipse2D.Double(x - r * 0.85, y - r * 2.55, r * 1.6, r * 1.6));
                g.setColor(new Color(0x6fb33f)); g.fill(new Ellipse2D.Double(x - r * 0.6, y - r * 2.4, r, r * 0.8));
            }
        }
        for (Linha l : s.linhas)
            for (Onibus b : l.onibus) {
                Pt c = em(l.rota, b.d);
                double cos = Math.cos(b.rumo), sen = Math.sin(b.rumo);
                Pt[] base = new Pt[4];
                double[][] q = {{-16, -7}, {16, -7}, {16, 7}, {-16, 7}};
                for (int k = 0; k < 4; k++) base[k] = new Pt(c.x + q[k][0] * cos - q[k][1] * sen, c.y + q[k][0] * sen + q[k][1] * cos);
                solido(g, base, 2, 14, l.cor, l.cor.brighter(), true);
            }

        Bloco sobre = mouse == null ? null : bloco(mundo(mouse));
        Area escuro = new Area(new Rectangle(getWidth(), getHeight()));
        s.blocos.forEach(x -> escuro.subtract(new Area(quadrado(x))));
        if (sobre != null && !s.blocos.contains(sobre)) {
            escuro.subtract(new Area(quadrado(sobre)));
            g.setColor(new Color(11, 18, 32, 50));
            g.fill(quadrado(sobre));
        }
        g.setColor(new Color(11, 18, 32, 125));
        g.fill(escuro);
        if (sobre != null) { g.setColor(new Color(0xffd83a)); g.setStroke(new BasicStroke(6)); g.draw(quadrado(sobre)); }
        for (Parada p : s.paradas) { // placa de ponto
            Point2D q = tela(p.p, 0);
            g.setColor(CONTORNO); g.fillRect((int) q.getX() - 2, (int) q.getY() - 24, 4, 24);
            boolean escolhida = rascunho != null && rascunho.paradas.contains(p);
            face(g, new Rectangle2D.Double(q.getX() - 9, q.getY() - 36, 18, 15), new Color(escolhida ? 0xff7a1a : 0xffd83a));
        }
    }

    static void janela(Graphics2D g, int x, int y, int w, int h) {
        g.setColor(new Color(0x8b6b45)); g.fillRect(x, y, w, h);
        g.setColor(new Color(0xc9a878)); g.fillRect(x, y, w, 3); g.fillRect(x, y, 3, h);
        g.setColor(new Color(0x4a3520)); g.fillRect(x, y + h - 3, w, 3); g.fillRect(x + w - 3, y, 3, h);
    }

    protected void paintComponent(Graphics gr) {
        super.paintComponent(gr);
        BufferedImage img = new BufferedImage(Math.max(1, getWidth() / PIXEL), Math.max(1, getHeight() / PIXEL), BufferedImage.TYPE_INT_RGB);
        Graphics2D w = img.createGraphics();
        w.scale(1.0 / PIXEL, 1.0 / PIXEL); // desenha pequeno, sem suavização
        mundoPixelado(w);
        w.dispose();
        Graphics2D g = (Graphics2D) gr.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(img, 0, 0, img.getWidth() * PIXEL, img.getHeight() * PIXEL, null);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));
        for (Parada p : s.paradas) {
            Point2D q = tela(p.p, 0);
            g.setColor(CONTORNO);
            g.drawString(String.valueOf((int) p.fila), (int) q.getX() - (p.fila >= 10 ? 8 : 4), (int) q.getY() - 24);
        }
        if (mouse != null && vizinho(bloco(mundo(mouse))) && !s.blocos.contains(bloco(mundo(mouse)))) {
            int x = mouse.x - 50, y = mouse.y - 66;
            janela(g, x, y, 100, 52);
            g.setColor(Color.WHITE); g.setStroke(new BasicStroke(3));
            g.drawArc(x + 44, y + 7, 12, 14, 0, 180); g.fillRect(x + 41, y + 14, 18, 13);
            g.drawString("R$ " + (int) preco(), x + 25, y + 43);
            if (!baixados.containsKey(bloco(mundo(mouse)))) { janela(g, x - 10, y + 54, 120, 22); g.setColor(Color.WHITE); g.drawString("carregando…", x + 6, y + 70); }
        }
        String topo = String.format("Caixa R$ %,.0f   Passageiros %d   Blocos %d   %dx", s.dinheiro, s.entregues, s.blocos.size(), velocidade);
        String[] textos = {topo, aviso};
        for (int i = 0; i < 2; i++) {
            int larg = g.getFontMetrics().stringWidth(textos[i]) + 28, x = (getWidth() - larg) / 2, y = 10 + i * 36;
            janela(g, x, y, larg, 30);
            g.setColor(i == 0 ? new Color(0xffe680) : Color.WHITE);
            g.drawString(textos[i], x + 14, y + 20);
        }
        g.dispose();
    }

    JPanel barra() {
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        barra.setBackground(new Color(0x6e5334));
        botao(barra, "⚑ Parada", () -> {
            criandoParada = !criandoParada;
            aviso = criandoParada ? "Clique perto de uma rua. Botão direito remove." : "Modo parada desligado.";
        });
        botao(barra, "+ Nova linha / Concluir", () -> {
            if (rascunho == null) { rascunho = new Linha(); criandoParada = false; aviso = "Clique nas paradas na ordem. A linha custa R$ 8000."; }
            else concluirLinha();
        });
        botao(barra, "▣ + Ônibus (R$ 6000)", () -> {
            if (s.linhas.isEmpty() || s.dinheiro < 6000) { aviso = "É preciso ter uma linha e R$ 6000."; return; }
            Linha l = s.linhas.stream().min(Comparator.comparingInt(x -> x.onibus.size())).get();
            s.dinheiro -= 6000;
            l.onibus.add(new Onibus());
            aviso = "Ônibus adicionado.";
        });
        botao(barra, "◷ Velocidade", () -> velocidade = velocidade == 1 ? 3 : velocidade == 3 ? 0 : 1);
        botao(barra, "⌕ Cidade", this::buscarCidade);
        botao(barra, "↺ Recomeçar", () -> {
            if (JOptionPane.showConfirmDialog(this, "Apagar o jogo?", "Recomeçar", JOptionPane.YES_NO_OPTION) != 0) return;
            double la = s.lat, lo = s.lon;
            s = new Estado(); s.lat = la; s.lon = lo; grafo.clear(); rascunho = null; pausaAte = 0; limparPrevia();
        });
        return barra;
    }
    void botao(JPanel p, String texto, Runnable acao) {
        JButton b = new JButton(texto);
        b.setFocusPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(true);
        b.setBackground(new Color(0xa8845a));
        b.setForeground(new Color(0x1f1408));
        b.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED, new Color(0xe0c296), new Color(0x3d2a16)), BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        b.addActionListener(e -> { if (!baixando) acao.run(); repaint(); });
        p.add(b);
    }
    void buscarCidade() {
        if (!s.paradas.isEmpty() && JOptionPane.showConfirmDialog(this, "Mudar de cidade apaga a partida. Continuar?", "Cidade", JOptionPane.YES_NO_OPTION) != 0) return;
        String nome = JOptionPane.showInputDialog(this, "Cidade, estado:");
        if (nome == null || nome.isBlank()) return;
        try {
            Document d = baixar("https://nominatim.openstreetmap.org/search?format=xml&limit=1&q=" + URLEncoder.encode(nome, StandardCharsets.UTF_8), null);
            Element e = (Element) d.getElementsByTagName("place").item(0);
            double novaLat = Double.parseDouble(e.getAttribute("lat")), novaLon = Double.parseDouble(e.getAttribute("lon"));
            s = new Estado(); grafo.clear(); rascunho = null; pausaAte = 0;
            s.lat = Double.parseDouble(e.getAttribute("lat"));
            s.lon = Double.parseDouble(e.getAttribute("lon"));
            s.camX = s.camY = 550;
            limparPrevia();
            aviso = "Cidade: " + nome + ". Carregando o primeiro lote…";
        } catch (Exception e) { aviso = "Cidade não encontrada."; }
    }

    void salvar() {
        try (ObjectOutputStream o = new ObjectOutputStream(new FileOutputStream(SAVE))) { o.writeObject(s); }
        catch (IOException e) { aviso = "Não foi possível salvar."; }
    }
    void abrir() {
        if (!SAVE.exists()) return;
        try (ObjectInputStream i = new ObjectInputStream(new FileInputStream(SAVE))) {
            s = (Estado) i.readObject();
            s.ruas.forEach(this::ligar);
        } catch (Exception e) { aviso = "Não consegui ler a partida salva."; }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            LinhaPropria j = new LinhaPropria();
            j.abrir();
            JFrame f = new JFrame("Linha Própria");
            f.add(j);
            f.add(j.barra(), BorderLayout.SOUTH);
            f.pack();
            f.setLocationRelativeTo(null);
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.addWindowListener(new WindowAdapter() { public void windowClosing(WindowEvent e) { j.salvar(); } });
            f.setVisible(true);
            new javax.swing.Timer(2500, e -> j.buscarPrevia()).start();
            long[] antes = {System.nanoTime()};
            new javax.swing.Timer(30, e -> {
                long agora = System.nanoTime();
                j.passo(Math.min((agora - antes[0]) / 1e9, 0.1) * j.velocidade);
                antes[0] = agora;
                j.repaint();
            }).start();
        });
    }
}
