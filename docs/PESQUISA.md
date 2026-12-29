# Mi Band 5 como mini GPS de moto: pesquisa (2026-12-29)

Hardware: Mi Band 5 + Galaxy S23 Ultra. O celular calcula a rota; a pulseira só exibe e vibra.
Nada aqui foi testado ainda na pulseira do projeto.

## Limites da Band 5
- Não roda apps. Mostra: notificações, tela de música, watchfaces.
- Tela 126x294, sem always-on: apaga sozinha; uma notificação nova acende e vibra.
- Aceita uma conexão BLE por vez (Zepp Life OU Gadgetbridge OU app próprio).
- Auth key de 16 bytes, gerada no servidor ao parear com o Zepp Life. Desparear pelo app ou reset invalida a chave.

## Projetos
| Projeto | Serve para | Observação |
|---|---|---|
| [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) | Base pronta | Band 5 "highly supported"; exige auth key. Navegação só pelo modo genérico ("Allow unsupported devices"): distância no título, instrução no corpo (segundo a documentação) |
| [StarPath](https://github.com/LiberiFatali/starpath) | Código de referência | GPL-3.0, v0.23 (dez/2026). Só interpreta textos em inglês (e ícones); NÃO mostra distância até a curva; exige Zepp OU Gadgetbridge, Zepp Life não testado |
| [Navigator for Mi Band](https://play.google.com/store/apps/details?id=com.re.mibandmaps) | Alternativa pronta, paga | Lista a Band 5; preço e situação atual não confirmados |
| [miband5-ai-desk-indicator](https://github.com/ljs700709/miband5-ai-desk-indicator) | BLE direto (Python, MIT) | Texto, vibração e troca de watchface em 1-2,3 s (medição do autor) |
| [miband5-ble](https://github.com/Erencv/miband5-ble) | Protocolo (MIT) | PROTOCOL.md, firmware 1.0.2.66 |
| [GMapsParser](https://github.com/3v1n0/GMapsParser) | Parser do Maps | Parado desde 2022 |
| [huami-token](https://codeberg.org/argrento/huami-token) | Obter a auth key | Ver também o [guia](https://gadgetbridge.org/basics/pairing/huami-xiaomi-server/) |

## Notificação do Google Maps (lido no Gadgetbridge, GoogleMapsNotificationHandler)
- `android.title` = distância até a curva; `android.text` = instrução/rua; `android.subText` = "13 min · 4.6 mi · 11:55 ETA".
- Direção = largeIcon reduzido a 32x32 1bpp e comparado com ícones conhecidos (independe do idioma).
- O horário de chegada só é lido se o texto contiver "ETA" (provável falha em português).
- "Live Updates" do Maps impede a leitura: desligar em Configurações > Apps > Maps > Notificações (issue #5420).

## Protocolo útil
- Auth: serviço fee1, char 0009, AES-128-ECB: `02 00` -> desafio -> `03 00 + AES(desafio)`.
- Texto: char 0020 (chunked), tipo 0; no código do Gadgetbridge o limite padrão é 230 bytes.
- Música: char 0020, tipo 3; artista/álbum/faixa.
- Vibrar: 2a06 <- 03; parar: 00.
- NUNCA enviar firmware (.fw): risco de brick.

## Caminhos
1. **Teste sem programar**: Gadgetbridge + Google Maps.
2. **App próprio (recomendado se 1 não bastar)**: lê a notificação do Maps em português e publica
   uma curta ("→ 200 m / Rua X") só em marcos (ex.: 500 m, 200 m, agora). Zepp Life ou Gadgetbridge
   espelha; via Zepp Life não precisa da auth key.
3. **BLE direto**: o app fala com a pulseira. Permite vibração por direção e seta grande como
   watchface. Precisa da auth key; 1-2 s por troca, e a tela continua apagando.

## Ideias a validar
- App publicar uma MediaSession falsa para a tela de música mostrar "→ 200 m" ao vivo.
- Quanto tempo a tela fica acesa e se as setas Unicode aparecem na fonte da pulseira.



# Decisões e achados, parte 2 (2026-12-29)
Decidido: app Android próprio; pulseira presa ao guidão; Maps ou Waze, com radares na tela;
tela sempre acesa, ou apagando em retas longas e reacendendo com um toque.

- **Tela acesa: em aberto.** Não achei ajuste de tempo de tela para a Band 5. Candidatas: chamada recebida, música, notificações repetidas. Testar com `bancada/`.
- **Radarbot**: a ajuda oficial só descreve aviso por voz em segundo plano; notificação com texto não confirmada.
- **Radares próprios**: OpenStreetMap/Overpass (`highway=speed_camera`, Brasil) = 10.323 pontos, 8.880 com maxspeed. Licença ODbL (dar crédito). ANTT tem CSV com sentido e limite, mas o site recusou a conexão.
- **Waze**: canal "Waze Navigation Instructions"; título = distância, texto = rua, seta em largeIcon (hud-bridge) ou smallIcon (pulsarnav). Sem horário de chegada. Com o Waze aberto na tela, o hud-bridge recorre a captura de tela: conferir no S23.
- **Samsung/Now Bar**: Maps também pode usar extras `android.ongoingActivityNoti.*` (pulsarnav).
- Referências: [pulsarnav](https://github.com/Az-har/pulsarnav) (MIT), [hud-bridge](https://github.com/Haphazard666/hud-bridge) (GPLv3), [outro-lm01-motonav](https://github.com/Zaedhamzah/outro-lm01-motonav) (sem licença visível: não copiar).

# Captura real do Maps no S23 (2026-12-29)
Ver `capturas/maps-s23-android17.json`. Título = "distância · instrução"; subText = "Chegada: HH:MM"; primaryInfo = distância; secondaryInfo = rua; progressMax parece ser o total da rota em metros (confirmar em movimento). Funciona com Live Updates LIGADO: nosso app não precisa que ele seja desligado. Formato diferente do que o Gadgetbridge espera (título só com distância, subText com 3 partes).
Falta capturar: Waze (em segundo plano e na tela), Radarbot, rotatória/saída, recálculo e chegada.

## Waze 5.16.0.2 no S23, em segundo plano (2026-12-29)
1ª tentativa: só a notificação "Ativo. Toque para abrir." (CLOSE_WAZE_CHANNEL), sem distância/rua/seta. Causa indefinida: conferir se a rota foi mesmo iniciada, a categoria de navegação nas notificações do app e a sobreposição (SYSTEM_ALERT_WINDOW não concedida). Alternativa: leitura de tela por acessibilidade.

**Decisão (2026-12-29): primeira versão só com Google Maps + radares próprios.** O canal "Waze Navigation Instructions" existe e está ativo, mas nada foi publicado nele nos testes. O Waze também tem um canal "Waze Alerters" (talvez alertas de via/radar), a investigar se voltarmos ao Waze.

# App Android (2026-12-29)
`app-android/`: v0.1 lê a notificação do Maps e mostra na tela do celular a prévia da pulseira. Compilar: ver COMPILAR.md.
Falta: validar no S23, seta pela imagem quando o texto não bastar, radares, envio para a pulseira.
