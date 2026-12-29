# Como contribuir

O SobreVia está no começo, e relatos de quem tem outra pulseira ou outro celular ajudam muito.

**Relatar um problema:** diga o modelo da pulseira e o firmware, o celular e a versão do Android, o que esperava e o que aconteceu.

**Notificação do Maps diferente:** veja o formato em [`capturas/`](capturas) e mande o seu do mesmo jeito. Troque nomes de rua e horários por exemplos.

**Enviar código:** rode os testes antes (`bash app-android/compilar.sh` e, em `bancada/`, `python -m unittest`). Novos formatos do Maps precisam de um teste com a captura.

**Nunca publique** a chave da pulseira, o endereço Bluetooth, endereços com `code=`, nem rotas reais.

Contribuições entram sob a licença [AGPL-3.0](LICENSE). Não aceitamos nada que grave firmware na pulseira.
