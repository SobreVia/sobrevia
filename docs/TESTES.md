# Testes

O que foi testado, onde, como e o que ainda falta. Datas: 29 e 30/12/2026, versões 0.22 e 0.23.

> **Nenhum teste foi feito em movimento.** Tudo abaixo aconteceu parado, sobre a mesa.

## Equipamento

| Item | Modelo |
|---|---|
| Pulseira | Mi Smart Band 5, firmware 1.0.2.78 |
| Celular | Galaxy S23 Ultra, Android 17, em português |
| Navegação | Google Maps, com rota real iniciada |
| PC | Linux, com cabo USB (celular) e Bluetooth (pulseira) |

## Na pulseira

O registro do app mostra o que foi enviado. O que apareceu na tela foi conferido a olho, por uma pessoa.

| Teste | Como | Resultado |
|---|---|---|
| Autenticar e enviar texto | PC, por Bluetooth | Funciona, mas a letra é pequena |
| Aviso de texto pelo app | Botão de teste | Funciona, com a mesma letra pequena |
| Trocar a tela inteira | 8 telas seguidas, depois 9 | Todas aceitas, em 0,9 a 2 s cada |
| Reenviar a imagem a cada 3 s para segurar a tela | Viagem simulada | **Falhou:** só se via "sincronizando" |
| Reconectar | Desligar e ligar 3 vezes | 3 de 3, em cerca de 1 s |
| Acender a tela sem imagem | Vibração, imagem repetida, aviso, mudança de hora e chamada | Só a chamada acendeu |
| Manter acesa | Chamada curta a cada 8 s | Ficou acesa |
| Atualizar os metros | Mudar minuto, hora ou dia; chamada de 0,15 s | Só com a chamada |
| Viagem simulada | Curva de 900 m a zero e radar de 60, a 72 km/h, 66 s | Aprovada |
| Bateria no canto, na viagem (0.23) | Viagem simulada completa | Apareceu certo |
| Bateria e batimentos no relógio (0.23) | Desligar o painel | Apareceu certo |
| Fim da viagem | Desligar o painel | Relógio próprio, com a hora certa |

**Falhas achadas e corrigidas:** preparo da conexão em duplicidade, tela que podia se perder na fila e imagem recusada sem nova tentativa.

## No celular

| Teste | Resultado |
|---|---|
| Ler distância, instrução, rua e chegada de uma rota real do Maps | Funciona |
| Waze em segundo plano | Não publica as curvas; ficou de fora |

## Automáticos

Rodam a cada envio ao GitHub ([resultados](https://github.com/SobreVia/sobrevia/actions)).

- **App, 20 testes:** leitura do Maps com o formato real capturado, manobras, distâncias, protocolo e autenticação, montagem do mostrador, campos de bateria e batimentos, distância pelo relógio, ritmo das telas em uma aproximação completa, radares só à frente, aviso de excesso, polícia, pedágio e fim da viagem.
- **Bancada, 13 testes:** protocolo e programas que obtêm a chave.

Para rodar: [COMPILAR.md](COMPILAR.md) e, em `bancada/`, `python -m unittest`.

## O que falta testar

- [ ] Uma volta real de moto: tempo dos avisos, vibração, leitura no sol
- [ ] Radares, polícia e pedágios na rua
- [ ] Bateria da pulseira e do celular em uma viagem longa
- [ ] Batimentos e bateria mudando sozinhos no relógio, horas depois de desligar o app
- [ ] Celular no bolso, com a tela apagada, por horas
- [ ] Mapa offline do Google Maps
- [ ] Outros celulares, outras versões do Android e outros firmwares
- [ ] O APK de distribuição em um aparelho: os testes usaram a versão de desenvolvimento, do mesmo código

Testou? Conte no [fórum](https://github.com/SobreVia/sobrevia/discussions).
