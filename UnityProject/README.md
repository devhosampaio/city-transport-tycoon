# City Transport Tycoon — Unity Edition

A reconstrução em Unity fica nesta pasta. O projeto Java original permanece no repositório como referência e backup.

## Requisitos
- Unity 6 (6000.0 ou superior)
- Windows 10/11
- Git

## Abrir
No Unity Hub, selecione **Add project from disk** e escolha a pasta `UnityProject`.

Ao abrir a cena vazia, crie um GameObject chamado `Game` e adicione o componente `GameBootstrap`. Pressione Play para gerar a cidade demonstrativa.

## Controles da câmera
- Botão direito + mover mouse: orbitar
- Botão do meio + mover mouse: deslocar
- Scroll: aproximar / afastar

## Importação OSM (primeiro protótipo)
O importador `OsmXmlImporter` lê arquivos OSM em XML (`.osm`) locais, importa somente as vias e constrói pista e calçadas integradas em uma única malha com submalhas. Prédios, árvores e mobiliário urbano são gerados pelo jogo, não importados do OSM.

O ponto de origem geográfica deve ser informado em latitude/longitude. A escala padrão é 1 unidade Unity por metro.

> A leitura de PBF, seleção de cidade e carregamento por chunks serão implementados nas próximas etapas. Não use consultas Overpass em tempo real para montar a cidade inteira.

## Direção visual
Realismo estilizado: escala urbana coerente, materiais PBR, sombras suaves, iluminação natural, ruas com calçadas integradas, edifícios procedurais variados e veículos 3D detalhados. O protótipo inicial usa formas temporárias para validar a base técnica; os modelos finais substituirão esses volumes.

## Estrutura
- `Assets/Scripts/Core`: inicialização e configuração da cena
- `Assets/Scripts/Camera`: câmera de gestão em órbita
- `Assets/Scripts/World`: geração procedural e importação OSM
- `Packages`: dependências Unity
- `ProjectSettings`: versão mínima do editor
