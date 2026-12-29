# Teste de bancada: a tela fica acesa?

Desligue o Bluetooth do celular durante os testes (a pulseira aceita uma conexao por vez).
NAO desemparelhe a pulseira no Zepp Life: isso invalida a chave.

Preparacao (arquivos ficam no PC, fora do NAS):
- `~/.config/miband5/mac.txt`: endereco mostrado por `procurar`
- `~/.config/miband5/auth_key.txt`: chave de 32 caracteres hexadecimais

    PY=../.venv/bin/python
    $PY bancada.py procurar
    $PY bancada.py notificacao
    $PY bancada.py chamada
    $PY bancada.py musica

Anotar em cada teste: a tela ficou acesa do inicio ao fim? O texto trocou sozinho?
A seta apareceu? Coube na tela? Vibrou? Repetir com `--intervalo 8`.

## Obter a chave
Veja [docs/CHAVE.md](../docs/CHAVE.md).


