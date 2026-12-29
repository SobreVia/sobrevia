<p align="center"><img src="marca/png/capa.png" alt="SobreVia: sua pulseira velha, de volta à estrada"></p>

# SobreVia

Transforma uma **Xiaomi Mi Smart Band 5** em um painel de navegação para moto. O celular calcula a rota no Google Maps; a pulseira, presa ao guidão, mostra a próxima curva.

> **Em desenvolvimento. Ainda não dá para usar na rua.** O app já tem o caminho completo, do Maps à pulseira, mas ele ainda não foi testado em uma viagem.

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
| Enviar texto para a pulseira | Funciona a partir do PC, com letra pequena; no app, falta testar com a pulseira |
| Manter a tela da pulseira acesa | Em teste: é a principal dúvida do projeto |
| Avisos de radar | No app, com testes automáticos; falta validar na rua. Pode avisar de um radar da pista contrária |
| Waze | Fora da primeira versão |

## Como funciona

```
Google Maps ──notificação──▶ SobreVia (Android) ──Bluetooth──▶ Mi Band 5
                                   ▲
                    GPS + radares do OpenStreetMap
```

O app lê a notificação de navegação que o Maps já mostra. A posição do GPS só é usada para achar radares à frente, dentro do celular. Não usa API paga, não grava rotas e não tem permissão de internet.

## Conteúdo

| Pasta | O que tem |
|---|---|
| [`app-android/`](app-android) | O aplicativo, em Kotlin |
| [`bancada/`](bancada) | Ferramentas em Python para obter a chave e testar a pulseira pelo PC |
| [`capturas/`](capturas) | Formato real da notificação do Maps, sem dados pessoais |
| [`dados/`](dados) | Radares do Brasil |
| [`marca/`](marca) | Logo, ícone, cores e o gerador |
| [`docs/`](docs) | Documentação |

## Por onde começar

1. [Obter a chave da pulseira](docs/CHAVE.md)
2. [Testar a pulseira pelo PC](bancada/README.md)
3. [Compilar o app](docs/COMPILAR.md)

Quer ajudar? Veja [como contribuir](CONTRIBUTING.md). Para entender as decisões: [diário do projeto](docs/DIARIO.md) e [pesquisa técnica](docs/PESQUISA.md).

## Segurança

- Monte e ajuste tudo com a moto parada. Na rua, só olhe de relance.
- Os radares vêm de um mapa colaborativo: podem faltar, estar desatualizados ou valer para o outro sentido. Respeite a sinalização.
- A chave da pulseira dá controle sobre ela. Trate-a como uma senha.
- Este projeto não altera o firmware da pulseira.

## Créditos

- [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge): referência do protocolo da pulseira
- [huami-token](https://codeberg.org/argrento/huami-token) (MIT): acesso à chave pela conta
- [miband5-ble](https://github.com/Erencv/miband5-ble) e [miband5-ai-desk-indicator](https://github.com/ljs700709/miband5-ai-desk-indicator) (MIT): protocolo na Band 5
- [pulsarnav](https://github.com/Az-har/pulsarnav) (MIT) e [hud-bridge](https://github.com/Haphazard666/hud-bridge) (GPLv3): estudo das notificações do Maps e do Waze
- Radares: © colaboradores do [OpenStreetMap](https://www.openstreetmap.org/copyright), licença ODbL
- Fonte [Overpass](https://github.com/RedHatOfficial/Overpass), licença OFL

## Licença

Código sob [AGPL-3.0](LICENSE). Os dados de `dados/` seguem a ODbL e a fonte em `marca/fonte/` segue a OFL.

Projeto independente, sem vínculo com Xiaomi, Zepp, Google, Waze ou Radarbot.
