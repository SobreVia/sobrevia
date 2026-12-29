"""Busca a chave da SUA pulseira na conta Zepp Life (e-mail e senha).

A senha nao aparece na tela e nao e gravada. A chave vai para
~/.config/miband5/auth_key.txt e tambem nao e mostrada.
"""
import getpass
import os
import re
from pathlib import Path

from loguru import logger

logger.remove()  # o huami-token registra a senha nas mensagens de depuracao

from huami_token.errors import DeviceError, HuamiTokenError  # noqa: E402
from huami_token.zepp import ZeppClient, ZeppSession  # noqa: E402

CFG = Path.home() / ".config/miband5"


def escolher(aparelhos, mac: str) -> str:
    """Devolve a chave do aparelho com este MAC, ou explica por que nao deu."""
    for a in aparelhos:
        if a.mac.upper() == mac.upper():
            chave = a.auth_key.strip().lower().removeprefix("0x")
            if not re.fullmatch(r"[0-9a-f]{32}", chave):
                raise SystemExit("A pulseira esta na conta, mas sem uma chave valida.")
            return chave
    print("Aparelhos nesta conta:")
    for a in aparelhos:
        tem = bool(re.fullmatch(r"(0x)?[0-9a-fA-F]{32}", a.auth_key.strip()))
        print(f"  {a.mac}  ativo: {'sim' if a.active else 'nao'}  chave: {'sim' if tem else 'nao'}")
    print(f"Pulseira procurada: {mac}")
    raise SystemExit("A conta tem aparelhos, mas nao esta pulseira. "
                     "Se ela foi redefinida, o endereco pode ter mudado: atualize o mac.txt.")


def salvar(chave: str, pasta: Path = CFG) -> None:
    destino = pasta / "auth_key.txt"
    fd = os.open(destino, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, "w") as f:
        f.write(chave + "\n")
    destino.chmod(0o600)
    if destino.read_text().strip() != chave:
        raise SystemExit(f"Falha ao gravar {destino}")


def main() -> None:
    mac = (CFG / "mac.txt").read_text().strip()
    sessao = ZeppSession(input("E-mail da conta Zepp Life: ").strip(),
                         getpass.getpass("Senha (nao aparece ao digitar): "))
    try:
        sessao.login()
    except HuamiTokenError as e:
        raise SystemExit(f"Nao consegui entrar na conta ({e.code}). Confira e-mail e senha.")
    try:
        aparelhos = ZeppClient(sessao).get_devices()
    except DeviceError as e:
        raise SystemExit(f"Entrei na conta, mas nao achei a pulseira ({e.code}).")
    finally:
        try:
            sessao.logout()
        except Exception:
            print("Aviso: nao consegui encerrar a sessao no servidor.")
    salvar(escolher(aparelhos, mac))
    print(f"Chave salva com sucesso em {CFG / 'auth_key.txt'}")


if __name__ == "__main__":
    main()
