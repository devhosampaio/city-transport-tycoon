# City Transport Tycoon — Unity Edition

A reconstrução em Unity fica nesta pasta. O projeto Java original permanece no repositório como referência e backup.

## Requisitos
- Unity 6 (6000.0 ou superior)
- Windows 10/11
- Git

## Abrir
No Unity Hub, selecione **Add project from disk** e escolha a pasta `UnityProject`.
A cena inicial é criada automaticamente pelo editor. Pressione Play para abrir o menu principal sobre a cidade de demonstração.

## Primeiro fluxo jogável
- **Nova partida:** informa cidade, estado e nome da empresa.
- **Continuar:** recupera os dados básicos da última partida salva.
- **HUD:** exibe empresa, cidade, dia, horário e saldo.
- **Velocidade:** pausa e acelera o relógio da simulação (1x, 2x e 3x).
- **Menu de pausa:** permite continuar, salvar ou voltar ao menu.
- **Câmera:** botão direito + mouse para orbitar, botão do meio + mouse para deslocar e scroll para zoom.

Os painéis de Linhas, Garagem, Paradas e Cidade já estão estruturados na interface, mas os sistemas de gerenciamento serão implementados nas próximas etapas. O mapa atual continua sendo uma cidade demonstrativa; selecionar Teresina ainda não importa a malha real.

## Importação OSM (protótipo)
O importador `OsmXmlImporter` lê arquivos OSM XML (`.osm`) locais, importa somente as vias e constrói pista e calçadas integradas em uma única malha com submalhas. Prédios, árvores e mobiliário urbano serão gerados pelo jogo, não importados do OSM.

O ponto de origem geográfica deve ser informado em latitude/longitude. A escala padrão é 1 unidade Unity por metro. A leitura de PBF, seleção de cidade e carregamento por chunks ainda serão implementados. Não use consultas Overpass em tempo real para montar a cidade inteira.

## Direção visual
Realismo estilizado: escala urbana coerente, materiais PBR, sombras suaves, iluminação natural, ruas com calçadas integradas, edifícios procedurais variados e veículos 3D detalhados. Os volumes atuais são temporários e serão substituídos gradualmente.

## Estrutura
- `Assets/Scripts/Core`: inicialização, fluxo de partida, interface e sessão
- `Assets/Scripts/Camera`: câmera de gestão em órbita
- `Assets/Scripts/World`: geração procedural e importação OSM
- `Assets/Editor`: criação automática da cena inicial
- `Packages`: dependências Unity
- `ProjectSettings`: versão mínima do editor
