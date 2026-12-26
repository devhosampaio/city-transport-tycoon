# Linha Própria — Refatoração 05

Esta versão continua a organização gradual do projeto Java/Swing, preservando as regras de jogo e o formato de salvamento.

## O que mudou

- A simulação foi extraída de `LinhaPropria.java` para `SimulationEngine.java`.
- A nova classe concentra a geração de passageiros nas paradas, o deslocamento dos ônibus, o embarque e desembarque, a orientação dos veículos e os efeitos financeiros.
- `LinhaPropria.java` mantém o estado e a integração com a interface, delegando a atualização do tempo ao motor de simulação.
- O cálculo de comprimento e interpolação da rota também foi centralizado no motor.

## Como executar

Execute `Jogar.bat`. O arquivo compila os fontes antes de iniciar o jogo.

Requisito: JDK 21 ou superior.
