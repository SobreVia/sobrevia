<p align="center"><img src="marca/png/capa.png" alt="SobreVia: sua pulseira velha, de volta à estrada"></p>

<p align="center">
  <a href="https://github.com/SobreVia/sobrevia/actions/workflows/testes.yml"><img alt="Testes" src="https://github.com/SobreVia/sobrevia/actions/workflows/testes.yml/badge.svg"></a>
  <img alt="Android 13+" src="https://img.shields.io/badge/Android-13%2B-FFC20E">
  <a href="LICENSE"><img alt="AGPL-3.0" src="https://img.shields.io/badge/licen%C3%A7a-AGPL--3.0-16181A"></a>
  <a href="https://github.com/SobreVia/sobrevia/discussions"><img alt="Fórum" src="https://img.shields.io/badge/f%C3%B3rum-participe-FFC20E"></a>
</p>

# SobreVia

Transforma uma **Xiaomi Mi Smart Band 5** em um painel de navegação para moto. O celular calcula a rota no Google Maps; a pulseira, presa ao guidão, mostra a próxima curva.

> **Versão de testes.** Funciona sobre a mesa, com a pulseira real e uma viagem simulada. Ainda não foi testado em movimento: veja [o que foi testado](docs/TESTES.md).

<p align="center"><img src="marca/png/telas.png" width="680" alt="Telas da pulseira: setas de curva, retorno, rotatória, destino e radares, com a distância"></p>
<p align="center"><i>As telas que o app desenha. O fundo vermelho indica velocidade acima do limite.</i></p>

> 🇺🇸 SobreVia turns an old Mi Band 5 into a motorcycle navigation display: it reads Google Maps turns on Android and draws them full screen on the band. Work in progress, Portuguese only for now.

## A história

Toda casa tem uma gaveta onde a tecnologia vai se aposentar. Lá mora o carregador que não serve em nada, o fone de um lado só e, quase sempre, uma pulseira inteligente. Ela não quebrou. Só chegou um modelo mais novo.

E, no entanto, está tudo ali: uma tela colorida, Bluetooth, uma bateria que dura dias e um corpo que aguenta chuva. Descrita assim, nem parece uma pulseira velha. Parece um painel de moto.

A ideia nasceu dessa troca de olhar. Quem anda de moto conhece o dilema: ou o celular vai no guidão, exposto à vibração, à água e aos olhares, ou vai no bolso, e a curva certa passa. Mas o celular não precisa ser visto. Ele pode ir guardado, fazendo as contas, enquanto algo pequeno mostra só o que importa: *vire à esquerda, 80 metros*.

A pulseira não ajudou muito no começo. Ela só obedece a quem tem a sua chave, e a chave estava em uma conta que ninguém lembrava qual era. Foram várias portas erradas até a certa. Então a tela acendeu e mostrou, em letras miúdas: **→ 500 m**.

Era pouco, e era tudo: a pulseira estava de volta à estrada.

O nome veio daí. **Sobrevida** é o tempo a mais que se ganha. **Via** é por onde se vai. **SobreVia** é a vida extra de um aparelho que ainda tinha caminho pela frente.

## Situação

| Parte | Estado |
|---|---|
| Ler distância, instrução, rua e chegada do Google Maps | Lido de uma rota real (Galaxy S23 Ultra, Android 17, português) |
| App Android com prévia na tela do celular | Compila e tem testes; falta validar em movimento |
| Obter a chave da pulseira | Funciona com conta Google do Zepp Life |
| Seta grande com metros ao vivo | Funciona na pulseira em viagem simulada; falta validar em movimento |
| Avisos de texto | Funcionam, mas a letra é pequena |
| Manter a tela da pulseira acesa | Funciona na bancada, perto da curva ou o tempo todo; falta medir a bateria |
| Radares, polícia rodoviária e pedágios | No app, sem internet; falta validar na rua. Pode avisar de um ponto da pista contrária |
| Acidentes, obras e blitz | Só se o Maps escrever isso no aviso de navegação, o que ainda não vimos acontecer |
| Waze | Fora da primeira versão |

## Como funciona

```
Google Maps ──notificação──▶ SobreVia (Android) ──Bluetooth──▶ Mi Band 5
                                   ▲
                    GPS + radares do OpenStreetMap
```

O app lê a notificação de navegação que o Maps já mostra. A posição do GPS só é usada para achar radares à frente, dentro do celular. Não usa API paga, não grava rotas e não tem permissão de internet.

**As telas:** longe da curva, "siga em frente" com a distância e a próxima manobra; perto, a curva em tamanho grande. Perto de um radar, a placa com o limite, em fundo vermelho se você estiver acima dele. A velocidade do GPS antecipa os avisos na estrada.

<p align="center"><img src="marca/png/app.png" width="300" alt="Tela do app SobreVia: prévia da pulseira, bateria, botão Ligar painel e lista de conferência"></p>

**Bateria e batimentos:** a bateria da pulseira fica no canto durante a viagem. No relógio do fim, aparecem a bateria e os batimentos, preenchidos pela própria pulseira.

**O truque:** enviar uma imagem leva 1 segundo e mostra "sincronizando". Por isso o desenho vai uma vez só, e os metros são o *relógio* da pulseira: 11h35 vira "350 m". Uma chamada de 0,15 segundo acende a tela e atualiza o número. No fim da viagem, o app deixa um relógio comum com a hora certa. Detalhes em [docs/PAINEL.md](docs/PAINEL.md).

**Sem internet:** os pontos de alerta estão dentro do app. A rota depende do Google Maps: baixe antes o mapa offline da região.

## Conteúdo

| Pasta | O que tem |
|---|---|
| [`app-android/`](app-android) | O aplicativo, em Kotlin |
| [`bancada/`](bancada) | Ferramentas em Python para obter a chave e testar a pulseira pelo PC |
| [`capturas/`](capturas) | Formato real da notificação do Maps, sem dados pessoais |
| [`dados/`](dados) | Radares, polícia rodoviária e pedágios do Brasil |
| [`marca/`](marca) | Logo, ícone, cores e o gerador |
| [`docs/`](docs) | Documentação |

## Por onde começar

1. [Obter a chave da pulseira](docs/CHAVE.md)
2. [Baixar o APK](https://github.com/SobreVia/sobrevia/releases) e [instalar](docs/INSTALAR.md)

Para desenvolver: [compilar o app](docs/COMPILAR.md) e [testar a pulseira pelo PC](bancada/README.md).

Quer ajudar? Veja [como contribuir](CONTRIBUTING.md). Para entender as decisões: [diário do projeto](docs/DIARIO.md), [como o painel funciona](docs/PAINEL.md) e [pesquisa técnica](docs/PESQUISA.md).

## Segurança

- Durante a viagem o relógio da pulseira fica errado de propósito, o que bagunça o histórico de passos e sono do período. Desligue o painel pelo botão para a hora voltar.
- Monte e ajuste tudo com a moto parada. Na rua, só olhe de relance.
- Os radares vêm de um mapa colaborativo: podem faltar, estar desatualizados ou valer para o outro sentido. Respeite a sinalização.
- A chave da pulseira dá controle sobre ela. Trate-a como uma senha.
- Este projeto não altera o firmware da pulseira. O modo **seta grande** substitui o mostrador personalizado instalado nela; os de fábrica continuam.

## Créditos

- [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge): referência do protocolo da pulseira
- [huami-token](https://codeberg.org/argrento/huami-token) (MIT): acesso à chave pela conta
- [miband5-ai-desk-indicator](https://github.com/ljs700709/miband5-ai-desk-indicator) (MIT): envio de mostradores e o arquivo que serve de modelo
- [miband5-ble](https://github.com/Erencv/miband5-ble) (MIT): protocolo na Band 5
- [pulsarnav](https://github.com/Az-har/pulsarnav) (MIT) e [hud-bridge](https://github.com/Haphazard666/hud-bridge) (GPLv3): estudo das notificações do Maps e do Waze
- Radares: © colaboradores do [OpenStreetMap](https://www.openstreetmap.org/copyright), licença ODbL
- Fonte [Overpass](https://github.com/RedHatOfficial/Overpass), licença OFL

## Licença

Código sob [AGPL-3.0](LICENSE). Os dados de `dados/` seguem a ODbL e a fonte em `marca/fonte/` segue a OFL.

Projeto independente, sem vínculo com Xiaomi, Zepp, Google, Waze ou Radarbot.
