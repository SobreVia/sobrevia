# Como o painel ao vivo funciona

Descobertas na Mi Band 5, firmware 1.0.2.78, em 29/12/2026.

## O mostrador
Um arquivo de 23.660 bytes, enviado pelo canal de mostradores (tipo `0x08`), nunca pelo de firmware. `Mostrador.kt` parte de um modelo que já funciona e troca:

- **Fundo:** 126×294 pontos, 4 cores. É onde vai a seta grande ou a placa do radar.
- **20 peças de 42×60:** o que o relógio escolhe. O limite conhecido é de 3056 pontos por peça.

| Parte do relógio | Mostra |
|---|---|
| Dezena da hora | 1 = "0" final, 2 = "km" |
| Unidade da hora | 1 = "m", 2 = vazio |
| Dezena do minuto | vazio, 1 a 5 |
| Unidade do minuto | 0 a 9 |

`11:35` aparece como **350 m** e `22:12` como **12 km**. A partir de 60 km, a distância vai desenhada no fundo.

## Bateria e batimentos
São campos nativos do formato: a pulseira preenche os números sozinha, sem o app.

| Campo | Onde | Quando |
|---|---|---|
| Bateria (seção 9) | Canto superior direito: número e ícone de 9 níveis | Viagem e relógio |
| Batimentos (seção 4, item 4) | Canto superior esquerdo | Só no relógio |

Sem leitura, os batimentos mostram "--". `Mostrador.kt` acrescenta ao modelo 10 algarismos de 12×20, 9 ícones de 24×14 e o "--", e refaz o índice e a tabela de imagens. A descrição dos campos veio do projeto [watchface-js](https://github.com/Nadeflore/watchface-js).

O app também lê a bateria pelo Bluetooth (canal `0006`), ao conectar e a cada 5 minutos, para mostrar no celular.

## O que acende e o que redesenha

| Ação | Acende a tela | Atualiza os números |
|---|---|---|
| Enviar imagem | Sim, com "sincronizando" por 1 s | Sim |
| Acertar o relógio | Não | Só na próxima vez que a tela é refeita |
| Vibrar | Não | Não |
| Chamada de 0,15 s | Sim, por até 10 s | Sim, ao sumir |

## O ritmo
`PainelVivo.kt` decide a cada segundo: imagem só quando o desenho muda; relógio e chamada a cada 3 s perto da curva ou do radar, a cada 8 s até 1 km (ou 40 s de viagem). Em reta longa, ou parado por mais de 1 minuto, a tela pode apagar; um toque a acende.
