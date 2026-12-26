# Linha Própria — Refatoração 10

Esta versão continua a organização gradual do projeto Java/Swing, preservando as regras de jogo e o formato de salvamento.

## O que mudou

- A simulação foi extraída de `LinhaPropria.java` para `SimulationEngine.java`.
- A nova classe concentra a geração de passageiros nas paradas, o deslocamento dos ônibus, o embarque e desembarque, a orientação dos veículos e os efeitos financeiros.
- `LinhaPropria.java` mantém o estado e a integração com a interface, delegando a atualização do tempo ao motor de simulação.
- O cálculo de comprimento e interpolação da rota também foi centralizado no motor.
- A barra de ferramentas foi extraída para `GameToolbar.java`, preservando os seis comandos existentes.
- Os utilitários de desenho isométrico foram extraídos para `WorldRenderer.java`, incluindo projeção, polígonos, blocos e sólidos.
- A construção e ordenação dos elementos do cenário foram extraídas para `WorldSceneBuilder.java`, com cache da cena.
- A camada de informações da interface foi extraída para `GameHudRenderer.java`, mantendo indicadores, avisos e dica de compra de terrenos.
- Os eventos de mouse foram extraídos para `GameInputController.java`, centralizando clique, arrasto e zoom da câmera.

## Como executar

Execute `Jogar.bat`. O arquivo compila os fontes antes de iniciar o jogo.

Requisito: JDK 21 ou superior.


## Renderização voxel 3D

- A cena agora usa `Voxel3DRenderer`, um renderizador 3D por software com geometria tridimensional, projeção ortográfica isométrica e z-buffer para oclusão.
- Prédios e árvores são montados com voxels cúbicos; ônibus usam carroceria prismática com painéis de vidro.
- Ruas, pistas e calçadas são superfícies elevadas com espessura, em vez de apenas traços 2D.
- O renderizador não exige bibliotecas externas: continua compilando com o JDK 21 pelo `Jogar.bat`.
- A simulação, os dados do OpenStreetMap, os controles e os arquivos de salvamento continuam separados da camada gráfica.
