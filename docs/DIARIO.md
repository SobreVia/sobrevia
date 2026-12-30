# Diário do projeto

O que foi feito, na ordem, incluindo o que deu errado.

## 29/12/2026

### 1. A ideia
Usar uma Mi Band 5 como mini GPS de moto, com o celular calculando a rota. A pulseira não roda aplicativos: só mostra notificações, chamadas, música e mostradores. O projeto precisa caber nisso.

### 2. O que já existia
Gadgetbridge, StarPath e Navigator for Mi Band chegam perto. O StarPath só interpreta inglês e não mostra a distância até a curva; o Gadgetbridge só oferece navegação genérica para esta pulseira. Detalhes em [PESQUISA.md](PESQUISA.md).

### 3. Decisões
- App próprio, porque os prontos têm lacunas.
- Pulseira no guidão. A vibração deixa de ajudar, e a **tela acesa** vira o requisito crítico.
- Radares de uma base própria: o Radarbot só documenta aviso por voz em segundo plano. O OpenStreetMap tinha 10.323 radares no Brasil, 8.878 com limite de velocidade e 2.018 com direção.

### 4. Bancada de testes
Um programa em Python envia três tipos de tela (notificação, chamada e música) para medir qual fica acesa. O PC achou a pulseira, leu o firmware 1.0.2.78 e confirmou o método de autenticação. Faltava a chave.

### 5. Lendo o Google Maps
Com o celular no cabo, uma rota real mostrou que a notificação traz distância, instrução, rua, chegada e a seta como imagem, em português. Funciona com os Live Updates ligados. O formato está em [`capturas/`](../capturas).

Tropeços: faltava a regra USB do Linux, e o cabo caiu várias vezes.

### 6. Waze
Em segundo plano, só publicou "Ativo. Toque para abrir.", apesar de ter um canal de navegação. A primeira versão ficou só com o Maps.

### 7. O aplicativo
Kit do Android instalado e versão 0.1 criada: lê o Maps e mostra a prévia na tela do celular. O teste principal usa o formato real capturado, com a rua trocada. A primeira compilação falhou porque o PC tinha Java só para executar, sem o compilador.

### 8. A chave
A parte mais difícil:
1. A chave não estava nos registros nem nas pastas acessíveis do celular. Root foi descartado.
2. O login pela conta Xiaomi funcionou, mas a conta tinha outra pulseira.
3. A tela "Conta e segurança" revelou que o Zepp Life usava o **Google**. Adicionar a Xiaomi falhava porque ela já era outra conta.
4. Entrar no Zepp Life com a Xiaomi não completou.
5. A solução foi voltar ao Google, parear de novo e buscar a chave pelo site da Zepp.

O passo a passo limpo está em [CHAVE.md](CHAVE.md).

### 9. Primeiro texto na pulseira
Os avisos de "500 m" a "AGORA" apareceram na tela. **A letra é pequena** para ler no guidão. O modo chamada também foi enviado sem erro; falta registrar como ele aparece e se segura a tela.

### 10. Nome e marca
"Punho" foi descartado: já havia um projeto com esse nome, também para um relógio da linha Xiaomi/Redmi. "Manopla" chegou a ter logo, mas não contava a parte mais importante: o reaproveitamento. Ficou **SobreVia**, de sobrevida + via. O app 0.4 recebeu o nome, o ícone e o identificador `io.github.sobrevia`.

### 11. Licença
AGPL-3.0, a mesma do Gadgetbridge.

### 12. O app fala com a pulseira
A versão 0.5 conecta por Bluetooth, autentica, reconecta sozinha e avisa por faixas de distância (1000, 500, 300, 200, 100 e 30 m). Também procura radares à frente pelo GPS e tem um botão de teste. Os testes automáticos passam; falta o teste com a pulseira.

### 13. A seta gigante
O app conectou e avisou, mas o texto era pequeno demais para o guidão. A saída foi trocar a **tela inteira**: o app desenha a seta, monta um mostrador de 126×294 pontos e envia. A pulseira aceitou oito telas seguidas, em 0,9 a 2 segundos cada.

### 14. Avisar na hora certa
As telas ganharam três fases (siga, curva, agora), e a velocidade do GPS passou a antecipar os avisos. Entraram 882 postos de polícia rodoviária e 501 pedágios, além dos radares.

Um teste de reconexão achou duas falhas: o preparo da conexão podia rodar duas vezes, e uma tela podia se perder na fila. Corrigidas, a pulseira reconectou três vezes seguidas em cerca de um segundo.

### 15. A tela que apagava
A pulseira apaga a tela em até 10 segundos e não tem comando para segurá-la. Reenviar a imagem a cada 3 segundos foi pior: só se via "sincronizando".

A saída veio de uma série de testes olhando para a pulseira:
- trocar a hora do relógio não mostra "sincronizando", então os números do mostrador podem virar distância;
- vibração, imagem repetida e mudança de hora não acendem a tela; uma chamada acende;
- os números só são redesenhados quando a chamada some, e 0,15 segundo basta.

Com isso, o desenho vai uma vez por manobra e os metros baixam a cada 3 segundos. Ao desligar, o app deixa um relógio próprio com a hora certa.

### 16. Bateria, batimentos e cara nova
Desenhar a bateria na imagem seria fácil, mas o número ficaria parado depois da viagem. O formato da Mi Band 5 tem campos próprios para isso, e a pulseira os preenche sozinha. A distância e a seta desceram um pouco para abrir espaço.

O app ganhou a identidade da marca: a pulseira em destaque sobre a placa amarela, a letra Overpass e a lista "Antes de sair", que confere as permissões.

## Próximos passos
- [ ] Validar o app com uma rota em movimento
- [ ] Reconhecer a seta pela imagem quando o texto não bastar
- [ ] Validar os avisos de radar na rua
