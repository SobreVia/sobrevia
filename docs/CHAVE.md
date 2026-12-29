# Obter a chave da pulseira

A Mi Band 5 só aceita comandos de quem tem a chave de 16 bytes criada no pareamento com o Zepp Life. Faça isto apenas com a sua pulseira.

**Regras de ouro**
- Desemparelhar no Zepp Life invalida a chave.
- Nunca publique a chave, o endereço da pulseira nem um endereço que contenha `code=`.

## Preparar

    python3 -m venv .venv
    .venv/bin/pip install -r bancada/requirements.txt
    mkdir -p -m 700 ~/.config/miband5
    cd bancada && ../.venv/bin/python bancada.py procurar

Desligue o Bluetooth do celular para a pulseira aparecer e grave o endereço dela em `~/.config/miband5/mac.txt`.

## Conta Google (caminho que funcionou aqui)

1. No Zepp Life, entre com o Google, pareie a pulseira e espere sincronizar.
2. No PC, abra <https://watchface.zepp.com> e entre com o mesmo Google. A página pode dizer "unauthorized"; o login vale mesmo assim.
3. Aperte F12, abra **Console** e cole o conteúdo de [`bancada/chave_navegador.js`](../bancada/chave_navegador.js). **Leia o código antes**: colar algo no Console dá a ele acesso à conta aberta. O Chrome pede para digitar `allow pasting`.
4. O arquivo `miband5_chave.txt` é baixado. Guarde-o no lugar certo e apague a cópia com:

       ../.venv/bin/python guardar_chave.py

## Outras contas

| Conta | Programa | Situação |
|---|---|---|
| Xiaomi | `chave_xiaomi.py` | O login funcionou, mas a pulseira testada não estava nessa conta |
| E-mail e senha | `pegar_chave.py` | Só testes simulados |

Para saber qual conta o Zepp Life usa: **Perfil → Configurações → Conta e segurança**. As que mostram "Adicionar" não estão em uso.
